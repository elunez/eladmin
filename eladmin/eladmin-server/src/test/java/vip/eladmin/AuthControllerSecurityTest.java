package vip.eladmin;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.properties.RsaProperties;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RsaUtils;
import vip.eladmin.controller.AuthController;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.system.auth.config.SecurityProperties;
import vip.eladmin.system.auth.service.LoginSecurityService;
import vip.eladmin.system.auth.service.OnlineUserService;
import vip.eladmin.system.auth.service.UserDetailsServiceImpl;
import vip.eladmin.system.auth.token.TokenProvider;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.model.req.AuthUserDto;
import vip.eladmin.system.model.resp.JwtUserDto;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerSecurityTest {

    @Mock private ConfigApi configApi;
    @Mock private LoginProperties loginProperties;
    @Mock private SecurityProperties properties;
    @Mock private ApplicationEventPublisher events;
    @Mock private PasswordEncoder encoder;
    @Mock private UserDetailsServiceImpl details;
    @Mock private LoginSecurityService security;
    @Mock private OnlineUserService sessions;
    @Mock private TokenProvider tokens;
    @InjectMocks private AuthController controller;

    private final String originalPrivateKey = RsaProperties.privateKey;
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @AfterEach
    void tearDown() {
        RsaProperties.privateKey = originalPrivateKey;
        SecurityContextHolder.clearContext();
    }

    @Test
    void lockedAccountIsRejectedBeforeDecryption() {
        AuthUserDto input = new AuthUserDto();
        input.setUsername(" alice ");
        input.setPassword("invalid-ciphertext");
        BadRequestException locked = new BadRequestException("账号已被临时锁定");
        when(details.prepareLogin("alice")).thenThrow(locked);

        assertSame(locked, assertThrows(BadRequestException.class, () -> controller.login(input, request)));
        verifyNoInteractions(encoder, tokens, sessions);
    }

    @Test
    void rejectedSessionDoesNotClearLoginFailuresOrAuthenticate() throws Exception {
        RsaUtils.RsaKeyPair pair = RsaUtils.generateKeyPair();
        RsaProperties.privateKey = pair.getPrivateKey();
        AuthUserDto input = new AuthUserDto();
        input.setUsername("Alice");
        input.setPassword(RsaUtils.encryptByPublicKey(pair.getPublicKey(), "test-password"));
        UserDto user = new UserDto();
        user.setId(7L);
        user.setUsername("alice");
        user.setPassword("test-hash");
        user.setEnabled(true);
        JwtUserDto principal = new JwtUserDto(user, Collections.emptyList());
        when(details.prepareLogin("Alice")).thenReturn(() -> principal);
        when(encoder.matches("test-password", "test-hash")).thenReturn(true);
        when(tokens.createToken(principal)).thenReturn("token");
        BadRequestException changed = new BadRequestException("账号信息已变更");
        doThrow(changed).when(sessions).save(principal, "token", request);

        assertSame(changed, assertThrows(BadRequestException.class, () -> controller.login(input, request)));
        verify(security).checkNotLocked(7L, "alice");
        verify(security, never()).clearLoginFailure(anyLong(), anyString());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}
