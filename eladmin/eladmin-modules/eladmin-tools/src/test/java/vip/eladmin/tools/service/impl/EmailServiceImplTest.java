package vip.eladmin.tools.service.impl;

import cn.hutool.extra.mail.MailAccount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.tools.model.entity.EmailConfig;
import vip.eladmin.tools.model.req.EmailVo;
import vip.eladmin.tools.repository.EmailRepository;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceImplTest {

    @Mock
    private EmailRepository emailRepository;

    private SmtpCredentialCipher credentialCipher;
    private EmailServiceImpl emailService;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[16];
        Arrays.fill(key, (byte) 7);
        credentialCipher = new SmtpCredentialCipher(Base64.getEncoder().encodeToString(key));
        emailService = new EmailServiceImpl(emailRepository, credentialCipher);
    }

    @Test
    void buildMailAccountUsesFullEmailByDefaultAndPrefersAuthUserWhenProvided() {
        EmailConfig config = baseConfig("465", "SSL");
        config.setUser("ELADMIN<\r\n>系统");
        MailAccount defaultAuth = emailService.buildMailAccount(config, "secret");
        assertEquals("sender@example.com", defaultAuth.getUser());
        assertEquals("ELADMIN系统<sender@example.com>", defaultAuth.getFrom());
        assertEquals("secret", defaultAuth.getPass());

        config.setAuthUser("AKIA_SMTP_USER");
        MailAccount customAuth = emailService.buildMailAccount(config, "secret");
        assertEquals("AKIA_SMTP_USER", customAuth.getUser());
    }

    @Test
    void buildMailAccountConfiguresSslStarttlsAndNoneMutuallyExclusively() {
        MailAccount ssl = emailService.buildMailAccount(baseConfig("465", "SSL"), "secret");
        assertTrue(ssl.isSslEnable());
        assertFalse(ssl.isStarttlsEnable());
        Properties sslProps = ssl.getSmtpProps();
        assertEquals("true", sslProps.getProperty("mail.smtp.ssl.enable"));
        assertEquals("TLSv1.2 TLSv1.3", sslProps.getProperty("mail.smtp.ssl.protocols"));
        assertEquals("true", sslProps.getProperty("mail.smtp.ssl.checkserveridentity"));
        assertNull(sslProps.getProperty("mail.smtp.starttls.enable"));
        assertEquals("10000", sslProps.getProperty("mail.smtp.connectiontimeout"));
        assertEquals("15000", sslProps.getProperty("mail.smtp.timeout"));
        assertEquals("15000", sslProps.getProperty("mail.smtp.writetimeout"));

        MailAccount starttls = emailService.buildMailAccount(baseConfig("587", "STARTTLS"), "secret");
        assertFalse(starttls.isSslEnable());
        assertTrue(starttls.isStarttlsEnable());
        Properties tlsProps = starttls.getSmtpProps();
        assertEquals("true", tlsProps.getProperty("mail.smtp.starttls.enable"));
        assertEquals("true", tlsProps.getProperty("mail.smtp.starttls.required"));
        assertEquals("true", tlsProps.getProperty("mail.smtp.ssl.checkserveridentity"));
        assertNull(tlsProps.getProperty("mail.smtp.ssl.enable"));

        MailAccount none = emailService.buildMailAccount(baseConfig("25", "NONE"), "secret");
        assertFalse(none.isSslEnable());
        assertFalse(none.isStarttlsEnable());
        Properties noneProps = none.getSmtpProps();
        assertNull(noneProps.getProperty("mail.smtp.ssl.enable"));
        assertNull(noneProps.getProperty("mail.smtp.starttls.enable"));
    }

    @Test
    void configValidatesInputsEncryptsAndPreservesPasswordWhenBlank() {
        EmailConfig invalidPort = baseConfig("70000", "SSL");
        assertThrows(BadRequestException.class, () -> emailService.config(invalidPort));

        EmailConfig invalidEmail = baseConfig("465", "SSL");
        invalidEmail.setFromUser("not-an-email");
        assertThrows(BadRequestException.class, () -> emailService.config(invalidEmail));

        EmailConfig invalidMode = baseConfig("465", "TLS10");
        assertThrows(BadRequestException.class, () -> emailService.config(invalidMode));

        EmailConfig firstSave = baseConfig("465", "SSL");
        firstSave.setPass("smtp-auth-code");
        when(emailRepository.save(any(EmailConfig.class))).thenAnswer(inv -> inv.getArgument(0));
        EmailConfig saved = emailService.config(firstSave);
        assertEquals("smtp-auth-code", credentialCipher.decrypt(saved.getPass()));
        assertEquals("SSL", saved.getSecurityType());

        EmailConfig updateWithoutPass = baseConfig("465", "SSL");
        updateWithoutPass.setHost("SMTP.EXAMPLE.COM");
        updateWithoutPass.setUser("ELADMIN 邮件系统");
        updateWithoutPass.setPass("   ");
        when(emailRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(saved));
        EmailConfig updated = emailService.config(updateWithoutPass);
        assertEquals(saved.getPass(), updated.getPass());
        assertEquals("ELADMIN 邮件系统", updated.getUser());
    }

    @Test
    void configRejectsBlankPasswordWhenSmtpTargetChanges() {
        EmailConfig saved = baseConfig("465", "SSL");
        saved.setId(1L);
        saved.setPass(credentialCipher.encrypt("smtp-auth-code"));
        when(emailRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(saved));

        EmailConfig changedHost = baseConfig("465", "SSL");
        changedHost.setHost("attacker.example.com");
        changedHost.setPass("");
        assertThrows(BadRequestException.class, () -> emailService.config(changedHost));

        EmailConfig changedPort = baseConfig("587", "SSL");
        changedPort.setPass("");
        assertThrows(BadRequestException.class, () -> emailService.config(changedPort));

        EmailConfig downgradedSecurity = baseConfig("465", "NONE");
        downgradedSecurity.setPass("");
        assertThrows(BadRequestException.class, () -> emailService.config(downgradedSecurity));

        EmailConfig changedAuthUser = baseConfig("465", "SSL");
        changedAuthUser.setAuthUser("other-smtp-user");
        changedAuthUser.setPass("");
        assertThrows(BadRequestException.class, () -> emailService.config(changedAuthUser));

        EmailConfig changedFromUserAsLogin = baseConfig("465", "SSL");
        changedFromUserAsLogin.setFromUser("other@example.com");
        changedFromUserAsLogin.setPass("");
        assertThrows(BadRequestException.class, () -> emailService.config(changedFromUserAsLogin));

        verify(emailRepository, never()).save(any(EmailConfig.class));

        EmailConfig changedTargetWithNewPass = baseConfig("587", "STARTTLS");
        changedTargetWithNewPass.setHost("new-smtp.example.com");
        changedTargetWithNewPass.setPass("new-smtp-auth-code");
        when(emailRepository.save(any(EmailConfig.class))).thenAnswer(inv -> inv.getArgument(0));
        EmailConfig updated = emailService.config(changedTargetWithNewPass);
        assertEquals("new-smtp.example.com", updated.getHost());
        assertEquals("587", updated.getPort());
        assertEquals("STARTTLS", updated.getSecurityType());
        assertEquals("new-smtp-auth-code", credentialCipher.decrypt(updated.getPass()));
    }

    @Test
    void sendAndNormalizeRecipientsRejectInvalidPayloads() {
        EmailVo vo = new EmailVo(Collections.singletonList("a@example.com"), "测试主题", "<p>正文</p>");
        assertThrows(BadRequestException.class, () -> emailService.send(vo, new EmailConfig()));

        EmailConfig saved = baseConfig("465", "SSL");
        saved.setId(1L);
        saved.setPass(credentialCipher.encrypt("secret"));

        EmailVo badSubject = new EmailVo(Collections.singletonList("a@example.com"), "标题\r\nBcc: evil@example.com", "<p>正文</p>");
        assertThrows(BadRequestException.class, () -> emailService.send(badSubject, saved));

        List<String> deduplicated = emailService.normalizeRecipients(Arrays.asList(" a@example.com ", "b@example.com", "a@example.com"));
        assertEquals(Arrays.asList("a@example.com", "b@example.com"), deduplicated);

        assertThrows(BadRequestException.class, () -> emailService.normalizeRecipients(Collections.singletonList("bad-email")));

        List<String> tooMany = new ArrayList<>();
        for (int i = 0; i < 51; i++) {
            tooMany.add("u" + i + "@example.com");
        }
        assertThrows(BadRequestException.class, () -> emailService.normalizeRecipients(tooMany));
    }

    private static EmailConfig baseConfig(String port, String securityType) {
        EmailConfig config = new EmailConfig();
        config.setHost("smtp.example.com");
        config.setPort(port);
        config.setUser("ELADMIN");
        config.setFromUser("sender@example.com");
        config.setSecurityType(securityType);
        return config;
    }
}
