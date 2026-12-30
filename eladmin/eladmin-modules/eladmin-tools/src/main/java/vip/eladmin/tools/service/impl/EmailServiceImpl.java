/*
 *  Copyright 2019-2025 Zheng Jie
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package vip.eladmin.tools.service.impl;

import cn.hutool.core.lang.Validator;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vip.eladmin.common.api.MailApi;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.MailMessage;
import vip.eladmin.tools.model.entity.EmailConfig;
import vip.eladmin.tools.model.req.EmailVo;
import vip.eladmin.tools.repository.EmailRepository;
import vip.eladmin.tools.service.EmailService;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

/**
 * 邮件配置与 SMTP 发信服务实现
 *
 * @author Zheng Jie
 * @date 2018-12-26
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService, MailApi {

    public static final String SECURITY_SSL = "SSL";
    public static final String SECURITY_STARTTLS = "STARTTLS";
    public static final String SECURITY_NONE = "NONE";

    private static final long SMTP_CONNECTION_TIMEOUT_MS = 10_000L;
    private static final long SMTP_IO_TIMEOUT_MS = 15_000L;
    private static final int MAX_RECIPIENTS = 50;
    private static final int MIN_PORT = 1;
    private static final int MAX_PORT = 65535;
    private static final String TLS_PROTOCOLS = "TLSv1.2 TLSv1.3";

    private final EmailRepository emailRepository;
    private final SmtpCredentialCipher credentialCipher;

    /**
     * 解析并校验 SMTP 加密方式；历史数据未显式指定时按端口推断默认值
     *
     * @param securityType 配置的加密方式
     * @param port         SMTP 端口
     * @return 规范化后的加密方式（SSL / STARTTLS / NONE）
     */
    public static String resolveSecurityType(String securityType, String port) {
        if (StringUtils.hasText(securityType)) {
            String normalized = securityType.trim().toUpperCase(Locale.ROOT);
            if (!SECURITY_SSL.equals(normalized)
                    && !SECURITY_STARTTLS.equals(normalized)
                    && !SECURITY_NONE.equals(normalized)) {
                throw new BadRequestException("不支持的 SMTP 加密方式，仅支持 SSL、STARTTLS 或 NONE");
            }
            return normalized;
        }
        String trimmedPort = port == null ? "" : port.trim();
        if ("587".equals(trimmedPort)) {
            return SECURITY_STARTTLS;
        }
        if ("25".equals(trimmedPort)) {
            return SECURITY_NONE;
        }
        return SECURITY_SSL;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmailConfig config(EmailConfig emailConfig) {
        if (emailConfig == null) {
            throw new BadRequestException("邮件配置不能为空");
        }
        String host = trimToNull(emailConfig.getHost());
        String fromUser = trimToNull(emailConfig.getFromUser());
        String displayUser = trimToNull(emailConfig.getUser());
        int port = parsePort(emailConfig.getPort());
        String securityType = resolveSecurityType(emailConfig.getSecurityType(), String.valueOf(port));
        if (host == null) {
            throw new BadRequestException("SMTP 地址不能为空");
        }
        if (fromUser == null || !Validator.isEmail(fromUser)) {
            throw new BadRequestException("发件人邮箱格式不正确");
        }
        if (displayUser == null) {
            throw new BadRequestException("发件人显示名称不能为空");
        }

        emailConfig.setId(1L);
        emailConfig.setHost(host);
        emailConfig.setPort(String.valueOf(port));
        emailConfig.setFromUser(fromUser);
        emailConfig.setUser(displayUser);
        emailConfig.setAuthUser(trimToNull(emailConfig.getAuthUser()));
        emailConfig.setSecurityType(securityType);

        if (StringUtils.hasText(emailConfig.getPass())) {
            emailConfig.setPass(credentialCipher.encrypt(emailConfig.getPass()));
        } else {
            EmailConfig saved = emailRepository.findByIdForUpdate(1L).orElse(null);
            if (saved != null && isSmtpTargetChanged(saved, emailConfig)) {
                throw new BadRequestException("修改 SMTP 地址、端口、加密方式或登录账号时，请重新输入 SMTP 密码");
            }
            String stored = saved == null ? null : saved.getPass();
            // 只有当前密钥能解密且未变更 SMTP 连接目标时，才允许留空沿用旧密码。
            credentialCipher.decrypt(stored);
            emailConfig.setPass(stored);
        }
        return emailRepository.save(emailConfig);
    }

    @Override
    public EmailConfig find() {
        Optional<EmailConfig> emailConfig = emailRepository.findById(1L);
        return emailConfig.orElseGet(EmailConfig::new);
    }

    @Override
    public void send(MailMessage message) {
        if (message == null) {
            throw new BadRequestException("邮件内容不能为空");
        }
        EmailVo emailVo = new EmailVo(message.getTos(), message.getSubject(), message.getContent());
        send(emailVo, find());
    }

    @Override
    public void send(EmailVo emailVo, EmailConfig emailConfig) {
        if (emailConfig == null || emailConfig.getId() == null) {
            throw new BadRequestException("请先配置，再操作");
        }
        if (emailVo == null) {
            throw new BadRequestException("邮件参数不能为空");
        }
        if (!StringUtils.hasText(emailVo.getSubject())) {
            throw new BadRequestException("邮件主题不能为空");
        }
        if (emailVo.getSubject().contains("\r") || emailVo.getSubject().contains("\n")) {
            throw new BadRequestException("邮件主题不能包含换行符");
        }
        if (!StringUtils.hasText(emailVo.getContent())) {
            throw new BadRequestException("邮件内容不能为空");
        }
        List<String> recipients = normalizeRecipients(emailVo.getTos());
        String password = credentialCipher.decrypt(emailConfig.getPass());
        JavaMailSenderImpl mailSender = buildMailSender(emailConfig, password);
        String fromUser = trimToNull(emailConfig.getFromUser());
        String displayName = sanitizeDisplayName(emailConfig.getUser());
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, StandardCharsets.UTF_8.name());
            if (StringUtils.hasText(displayName)) {
                helper.setFrom(fromUser, displayName);
            } else {
                helper.setFrom(fromUser);
            }
            helper.setTo(recipients.toArray(new String[0]));
            helper.setSubject(emailVo.getSubject().trim());
            helper.setText(emailVo.getContent(), true);
            mailSender.send(mimeMessage);
        } catch (Exception e) {
            log.warn("SMTP 邮件发送失败，异常类型 {}", e.getClass().getSimpleName());
            throw new BadRequestException("发送邮件失败，请检查 SMTP 配置和服务器状态");
        }
    }

    JavaMailSenderImpl buildMailSender(EmailConfig emailConfig, String password) {
        String host = trimToNull(emailConfig.getHost());
        String fromUser = trimToNull(emailConfig.getFromUser());
        if (host == null) {
            throw new BadRequestException("SMTP 地址不能为空");
        }
        if (fromUser == null || !Validator.isEmail(fromUser)) {
            throw new BadRequestException("发件人邮箱格式不正确");
        }
        int port = parsePort(emailConfig.getPort());
        String authUser = trimToNull(emailConfig.getAuthUser());
        String loginUser = authUser != null ? authUser : fromUser;
        String securityType = resolveSecurityType(emailConfig.getSecurityType(), String.valueOf(port));

        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setUsername(loginUser);
        sender.setPassword(password);
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.connectiontimeout", String.valueOf(SMTP_CONNECTION_TIMEOUT_MS));
        props.put("mail.smtp.timeout", String.valueOf(SMTP_IO_TIMEOUT_MS));
        props.put("mail.smtp.writetimeout", String.valueOf(SMTP_IO_TIMEOUT_MS));

        if (SECURITY_SSL.equals(securityType)) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.starttls.enable", "false");
            props.put("mail.smtp.ssl.protocols", TLS_PROTOCOLS);
            props.put("mail.smtp.ssl.checkserveridentity", "true");
        } else if (SECURITY_STARTTLS.equals(securityType)) {
            props.put("mail.smtp.ssl.enable", "false");
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.starttls.required", "true");
            props.put("mail.smtp.ssl.protocols", TLS_PROTOCOLS);
            props.put("mail.smtp.ssl.checkserveridentity", "true");
        } else {
            props.put("mail.smtp.ssl.enable", "false");
            props.put("mail.smtp.starttls.enable", "false");
        }
        return sender;
    }

    List<String> normalizeRecipients(List<String> tos) {
        if (tos == null || tos.isEmpty()) {
            throw new BadRequestException("收件人不能为空");
        }
        Set<String> deduplicated = new LinkedHashSet<>();
        for (String to : tos) {
            String trimmed = to == null ? "" : to.trim();
            if (!StringUtils.hasText(trimmed)) {
                throw new BadRequestException("收件人邮箱不能为空");
            }
            if (!Validator.isEmail(trimmed)) {
                throw new BadRequestException("收件人邮箱格式不正确：" + trimmed);
            }
            deduplicated.add(trimmed);
        }
        if (deduplicated.size() > MAX_RECIPIENTS) {
            throw new BadRequestException("单次最多支持向 " + MAX_RECIPIENTS + " 个收件人发送邮件");
        }
        return new ArrayList<>(deduplicated);
    }

    private static int parsePort(String portText) {
        String trimmed = trimToNull(portText);
        if (trimmed == null) {
            throw new BadRequestException("SMTP 端口须为 1~65535 之间的整数");
        }
        for (int i = 0; i < trimmed.length(); i++) {
            if (!Character.isDigit(trimmed.charAt(i))) {
                throw new BadRequestException("SMTP 端口须为 1~65535 之间的整数");
            }
        }
        int port;
        try {
            port = Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            throw new BadRequestException("SMTP 端口须为 1~65535 之间的整数");
        }
        if (port < MIN_PORT || port > MAX_PORT) {
            throw new BadRequestException("SMTP 端口须为 1~65535 之间的整数");
        }
        return port;
    }

    static String sanitizeDisplayName(String user) {
        if (!StringUtils.hasText(user)) {
            return "";
        }
        return user.replace("\r", "")
                .replace("\n", "")
                .replace("<", "")
                .replace(">", "")
                .trim();
    }

    private static boolean isSmtpTargetChanged(EmailConfig saved, EmailConfig updated) {
        String savedHost = trimToNull(saved.getHost());
        String updatedHost = trimToNull(updated.getHost());
        if (savedHost == null || updatedHost == null || !savedHost.equalsIgnoreCase(updatedHost)) {
            return true;
        }
        String savedPort = normalizeSavedPort(saved.getPort());
        String updatedPort = normalizeSavedPort(updated.getPort());
        if (!Objects.equals(savedPort, updatedPort)) {
            return true;
        }
        String savedSecurityType;
        try {
            savedSecurityType = resolveSecurityType(saved.getSecurityType(), saved.getPort());
        } catch (BadRequestException e) {
            return true;
        }
        String updatedSecurityType = resolveSecurityType(updated.getSecurityType(), updated.getPort());
        if (!Objects.equals(savedSecurityType, updatedSecurityType)) {
            return true;
        }
        return !Objects.equals(resolveLoginUser(saved), resolveLoginUser(updated));
    }

    private static String normalizeSavedPort(String portText) {
        String trimmed = trimToNull(portText);
        if (trimmed == null) {
            return null;
        }
        try {
            return String.valueOf(Integer.parseInt(trimmed));
        } catch (NumberFormatException e) {
            return trimmed;
        }
    }

    private static String resolveLoginUser(EmailConfig config) {
        String authUser = trimToNull(config.getAuthUser());
        return authUser != null ? authUser : trimToNull(config.getFromUser());
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
