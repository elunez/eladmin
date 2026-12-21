package vip.eladmin.system.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vip.eladmin.system.auth.config.SecurityProperties;
import vip.eladmin.system.auth.token.TokenProvider;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link TokenAuthApiImpl} 令牌在线校验与用户身份提取单元测试
 */
@ExtendWith(MockitoExtension.class)
class TokenAuthApiImplTest {

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private OnlineUserService onlineUserService;

    private SecurityProperties securityProperties;
    private TokenAuthApiImpl tokenAuthApi;

    @BeforeEach
    void setUp() {
        securityProperties = new SecurityProperties();
        securityProperties.setTokenStartWith("Bearer");
        tokenAuthApi = new TokenAuthApiImpl(securityProperties, tokenProvider, onlineUserService);
    }

    @Test
    void resolvesUserIdAndUsernameForValidTokenWithPrefix() {
        Claims claims = Jwts.claims()
                .subject("admin")
                .add(TokenProvider.AUTHORITIES_UID_KEY, 1L)
                .build();

        when(tokenProvider.loginKey("jwt-abc")).thenReturn("online:1");
        when(onlineUserService.matchesToken("online:1", "jwt-abc")).thenReturn(true);
        when(tokenProvider.getClaims("jwt-abc")).thenReturn(claims);

        assertTrue(tokenAuthApi.isValidToken("Bearer jwt-abc"));
        assertEquals(Long.valueOf(1L), tokenAuthApi.resolveUserId("Bearer jwt-abc"));
        assertEquals("admin", tokenAuthApi.resolveUsername("Bearer jwt-abc"));
    }

    @Test
    void returnsNullWhenSessionOfflineOrTokenBlank() {
        when(tokenProvider.loginKey("jwt-expired")).thenReturn("online:2");
        when(onlineUserService.matchesToken("online:2", "jwt-expired")).thenReturn(false);

        assertFalse(tokenAuthApi.isValidToken("jwt-expired"));
        assertNull(tokenAuthApi.resolveUserId("jwt-expired"));
        assertNull(tokenAuthApi.resolveUsername("jwt-expired"));
        assertNull(tokenAuthApi.resolveUserId("   "));
    }
}
