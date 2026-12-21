package vip.eladmin.system.auth.token;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.auth.service.OnlineUserService;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.model.resp.UserDto;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link TokenFilter} 用户 ID 绑定与会话状态校验单元测试
 */
@ExtendWith(MockitoExtension.class)
class TokenFilterTest {

    private static final String TOKEN = "jwt-token";
    private static final String LOGIN_KEY = "online_session:v2:test:jti";

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private OnlineUserService onlineUserService;

    @Mock
    private ObjectProvider<UserDetailsService> userDetailsServiceProvider;

    @Mock
    private UserDetailsService userDetailsService;

    private TokenFilter tokenFilter;

    @BeforeEach
    void setUp() {
        tokenFilter = new TokenFilter(tokenProvider, onlineUserService, userDetailsServiceProvider);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesWhenTokenUserIdMatchesLoadedUser() throws Exception {
        Claims claims = buildClaims("test", 2L);
        Authentication expectedAuth = new UsernamePasswordAuthenticationToken("test", TOKEN, Collections.emptyList());

        when(tokenProvider.getToken(any())).thenReturn(TOKEN);
        when(tokenProvider.loginKey(TOKEN)).thenReturn(LOGIN_KEY);
        when(onlineUserService.matchesToken(LOGIN_KEY, TOKEN)).thenReturn(true);
        when(tokenProvider.getClaims(TOKEN)).thenReturn(claims);
        when(tokenProvider.getUserId(claims)).thenReturn(2L);
        when(userDetailsServiceProvider.getIfAvailable()).thenReturn(userDetailsService);
        when(userDetailsService.loadUserByUsername("test")).thenReturn(buildJwtUser(2L, "test", true));
        when(tokenProvider.getAuthentication(TOKEN)).thenReturn(expectedAuth);

        tokenFilter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

        assertSame(expectedAuth, SecurityContextHolder.getContext().getAuthentication());
        verify(tokenProvider).checkRenewal(LOGIN_KEY);
        verify(onlineUserService, never()).logout(anyString());
    }

    @Test
    void rejectsAndRevokesSessionWhenTokenUserIdMismatchesReusedUsername() throws Exception {
        Claims claims = buildClaims("test", 2L);

        when(tokenProvider.getToken(any())).thenReturn(TOKEN);
        when(tokenProvider.loginKey(TOKEN)).thenReturn(LOGIN_KEY);
        when(onlineUserService.matchesToken(LOGIN_KEY, TOKEN)).thenReturn(true);
        when(tokenProvider.getClaims(TOKEN)).thenReturn(claims);
        when(tokenProvider.getUserId(claims)).thenReturn(2L);
        when(userDetailsServiceProvider.getIfAvailable()).thenReturn(userDetailsService);
        when(userDetailsService.loadUserByUsername("test")).thenReturn(buildJwtUser(3L, "test", true));

        tokenFilter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(tokenProvider, never()).checkRenewal(anyString());
        verify(onlineUserService).logout(TOKEN);
    }

    @Test
    void rejectsAndRevokesSessionWhenLoadedUserDisabled() throws Exception {
        Claims claims = buildClaims("test", 2L);

        when(tokenProvider.getToken(any())).thenReturn(TOKEN);
        when(tokenProvider.loginKey(TOKEN)).thenReturn(LOGIN_KEY);
        when(onlineUserService.matchesToken(LOGIN_KEY, TOKEN)).thenReturn(true);
        when(tokenProvider.getClaims(TOKEN)).thenReturn(claims);
        when(tokenProvider.getUserId(claims)).thenReturn(2L);
        when(userDetailsServiceProvider.getIfAvailable()).thenReturn(userDetailsService);
        when(userDetailsService.loadUserByUsername("test")).thenReturn(buildJwtUser(2L, "test", false));

        tokenFilter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(tokenProvider, never()).checkRenewal(anyString());
        verify(onlineUserService).logout(TOKEN);
    }

    @Test
    void rejectsAndRevokesSessionWhenLoadedUserNotFound() throws Exception {
        Claims claims = buildClaims("test", 2L);

        when(tokenProvider.getToken(any())).thenReturn(TOKEN);
        when(tokenProvider.loginKey(TOKEN)).thenReturn(LOGIN_KEY);
        when(onlineUserService.matchesToken(LOGIN_KEY, TOKEN)).thenReturn(true);
        when(tokenProvider.getClaims(TOKEN)).thenReturn(claims);
        when(tokenProvider.getUserId(claims)).thenReturn(2L);
        when(userDetailsServiceProvider.getIfAvailable()).thenReturn(userDetailsService);
        when(userDetailsService.loadUserByUsername("test")).thenThrow(new BadRequestException("用户不存在"));

        tokenFilter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(tokenProvider, never()).checkRenewal(anyString());
        verify(onlineUserService).logout(TOKEN);
    }

    @Test
    void rejectsWithoutRevokingWhenSystemErrorOccurs() throws Exception {
        Claims claims = buildClaims("test", 2L);

        when(tokenProvider.getToken(any())).thenReturn(TOKEN);
        when(tokenProvider.loginKey(TOKEN)).thenReturn(LOGIN_KEY);
        when(onlineUserService.matchesToken(LOGIN_KEY, TOKEN)).thenReturn(true);
        when(tokenProvider.getClaims(TOKEN)).thenReturn(claims);
        when(tokenProvider.getUserId(claims)).thenReturn(2L);
        when(userDetailsServiceProvider.getIfAvailable()).thenReturn(userDetailsService);
        when(userDetailsService.loadUserByUsername("test")).thenThrow(new IllegalStateException("db down"));

        tokenFilter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(tokenProvider, never()).checkRenewal(anyString());
        verify(onlineUserService, never()).logout(anyString());
    }

    private Claims buildClaims(String username, Long userId) {
        return Jwts.claims()
                .subject(username)
                .add(TokenProvider.AUTHORITIES_UID_KEY, userId)
                .build();
    }

    private JwtUserDto buildJwtUser(Long id, String username, boolean enabled) {
        UserDto user = new UserDto();
        user.setId(id);
        user.setUsername(username);
        user.setEnabled(enabled);
        return new JwtUserDto(user, Collections.emptyList());
    }
}
