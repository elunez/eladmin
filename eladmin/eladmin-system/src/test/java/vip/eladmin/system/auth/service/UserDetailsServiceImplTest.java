package vip.eladmin.system.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.system.model.resp.AuthorityDto;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.service.RoleService;
import vip.eladmin.system.service.UserService;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link UserDetailsServiceImpl} 规范用户名一致性校验与别名拒绝单元测试
 */
@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {

    @Mock
    private UserService userService;
    @Mock
    private RoleService roleService;
    @Mock
    private LoginSecurityService loginSecurity;
    @Mock
    private RedisUtils redis;
    private final UserCacheManager userCacheManager = new UserCacheManager();

    private UserDetailsServiceImpl userDetailsService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(userCacheManager, "redisUtils", redis);
        userDetailsService = new UserDetailsServiceImpl(userService, roleService, userCacheManager, loginSecurity);
    }

    @Test
    void cacheHitVerifiesPasswordWithoutDatabaseAndStaleRevisionReloadsUser() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
        UserDto previous = buildUser(1L, "admin", true);
        previous.setPassword(encoder.encode("previous"));
        JwtUserDto cached = new JwtUserDto(previous, Collections.emptyList());
        when(redis.get(LoginProperties.cacheKey + "admin", JwtUserDto.class)).thenReturn(cached);
        when(redis.get(CacheKey.ROLE_AUTH_REVISION + 1L, Long.class)).thenReturn(0L, 1L);

        when(loginSecurity.isLockEnabled()).thenReturn(true);
        assertSame(cached, userDetailsService.prepareLogin(" Admin ").get());
        verify(loginSecurity).checkNotLocked(1L, "Admin");
        verify(loginSecurity, never()).resolveAccountId(anyString());
        verifyNoInteractions(userService, roleService);

        UserDto current = buildUser(1L, "admin", true);
        current.setPassword(encoder.encode("current"));
        when(loginSecurity.resolveAccountId("Admin")).thenReturn(1L);
        when(userService.getLoginData("Admin")).thenReturn(current);
        List<AuthorityDto> authorities = Collections.singletonList(new AuthorityDto("ROLE_super_admin"));
        when(roleService.buildPermissions(current)).thenReturn(authorities);
        Supplier<JwtUserDto> login = userDetailsService.prepareLogin("Admin");
        verifyNoInteractions(userService, roleService);
        JwtUserDto refreshed = login.get();
        verify(loginSecurity).resolveAccountId("Admin");
        assertFalse(encoder.matches("previous", refreshed.getPassword()));
        assertTrue(encoder.matches("current", refreshed.getPassword()));
        assertEquals(1L, refreshed.getAuthorizationRevision());
        verify(redis).set(eq(LoginProperties.cacheKey + "admin"), same(refreshed), anyLong());
    }

    @Test
    void concurrentPasswordChangePreventsOldSnapshotFromBeingCached() {
        when(loginSecurity.resolveAccountId("admin")).thenReturn(1L);
        when(userService.getLoginData("admin")).thenReturn(buildUser(1L, "admin", true));
        when(redis.get(LoginProperties.cacheKey + "admin", JwtUserDto.class)).thenReturn(null);
        when(redis.get(CacheKey.ROLE_AUTH_REVISION + 1L, Long.class)).thenReturn(4L, 5L);
        assertThrows(BadRequestException.class, () -> userDetailsService.loadUserByUsername("admin"));
        InOrder order = inOrder(redis, userService);
        order.verify(redis).get(CacheKey.ROLE_AUTH_REVISION + 1L, Long.class);
        order.verify(userService).getLoginData("admin");
        order.verify(redis).get(CacheKey.ROLE_AUTH_REVISION + 1L, Long.class);
        verify(redis, never()).set(anyString(), any(), anyLong());
    }

    @Test
    void rejectsAliasesAndReassignedUsernameBeforeLoadingPermissions() {
        when(loginSecurity.resolveAccountId(anyString())).thenReturn(1L);
        when(userService.getLoginData(anyString())).thenReturn(buildUser(1L, "admin", true),
                buildUser(1L, "admin", true), buildUser(2L, "admin", true));
        for (String name : Arrays.asList("ádmín", "ａｄｍｉｎ", "admin")) {
            BadRequestException error = assertThrows(BadRequestException.class, () -> userDetailsService.loadUserByUsername(name));
            assertEquals("用户不存在", error.getMessage());
        }
        verifyNoInteractions(roleService);
        verify(redis, never()).set(anyString(), any(), anyLong());
    }

    @Test
    void unknownAccountIsRejectedOnlyAfterPrecheckWithoutSecondQuery() {
        when(loginSecurity.isLockEnabled()).thenReturn(true);
        when(loginSecurity.resolveAccountId("unknown")).thenReturn(null);
        Supplier<JwtUserDto> login = userDetailsService.prepareLogin("unknown");
        assertThrows(BadRequestException.class, login::get);
        verify(loginSecurity).resolveAccountId("unknown");
        verify(loginSecurity, never()).checkNotLocked(anyLong(), anyString());
        verifyNoInteractions(userService, roleService);
    }

    @Test
    void disabledAccountRemainsUncachedAndIsRejectedByTokenLookup() {
        when(loginSecurity.resolveAccountId("test")).thenReturn(2L);
        when(userService.getLoginData("test")).thenReturn(buildUser(2L, "test", false));
        assertThrows(BadRequestException.class, () -> userDetailsService.prepareLogin("test").get());
        assertThrows(BadRequestException.class, () -> userDetailsService.loadUserByUsername("test"));
        verifyNoInteractions(roleService);
        verify(redis, never()).set(anyString(), any(), anyLong());
    }

    private UserDto buildUser(Long id, String username, boolean enabled) {
        UserDto user = new UserDto();
        user.setId(id);
        user.setUsername(username);
        user.setEnabled(enabled);
        user.setPassword("$2a$10$hash");
        return user;
    }
}
