package vip.eladmin.system.auth.service;

import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.RoleService;
import vip.eladmin.system.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;

import java.util.Collections;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link LoginSecurityService} 连续失败计数、自动锁定与人工解锁单元测试
 */
@ExtendWith(MockitoExtension.class)
class LoginSecurityServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConfigApi configApi;

    @Mock
    private RedisUtils redisUtils;

    private LoginSecurityService service;

    @BeforeEach
    void setUp() {
        service = new LoginSecurityService(configApi, redisUtils, userRepository);
    }

    @Test
    void checkNotLockedPassesWhenUnlockedOrDisabled() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(0);
        service.checkNotLocked(1L, "admin");
        verifyNoInteractions(redisUtils);

        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(5);
        when(redisUtils.getExpire(CacheKey.LOGIN_LOCK_BY_ID + "1")).thenReturn(-2L);
        when(redisUtils.getExpire(CacheKey.LOGIN_LOCK + "admin")).thenReturn(-2L);
        assertDoesNotThrow(() -> service.checkNotLocked(1L, "admin"));
    }

    @Test
    void checkNotLockedThrowsWithRoundedUpMinutesWhenLocked() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(5);
        when(redisUtils.getExpire(CacheKey.LOGIN_LOCK_BY_ID + "1")).thenReturn(61L);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.checkNotLocked(1L, "admin"));
        assertTrue(ex.getMessage().contains("2 分钟"));
    }

    @Test
    void recordLoginFailureIncrementsThenLocksOnThreshold() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(3);
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_LOCK_MINUTES, 10)).thenReturn(15);

        when(redisUtils.increment(CacheKey.LOGIN_FAIL_COUNT_BY_ID + "2")).thenReturn(1L, 3L);

        String firstMsg = service.recordLoginFailure(2L);
        assertTrue(firstMsg.contains("还可尝试 2 次"));
        verify(redisUtils).expire(CacheKey.LOGIN_FAIL_COUNT_BY_ID + "2", 15L, TimeUnit.MINUTES);

        String thirdMsg = service.recordLoginFailure(2L);
        assertTrue(thirdMsg.contains("已临时锁定 15 分钟"));
        verify(redisUtils).set(CacheKey.LOGIN_LOCK_BY_ID + "2", "1", 15L, TimeUnit.MINUTES);
        verify(redisUtils).del(CacheKey.LOGIN_FAIL_COUNT_BY_ID + "2");
    }

    @Test
    void recordLoginFailureFallsBackWhenLockMinutesInvalidOrDisabled() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(0);
        assertEquals("登录密码错误", service.recordLoginFailure(3L));
        verifyNoInteractions(redisUtils);

        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(2);
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_LOCK_MINUTES, 10)).thenReturn(0);
        when(redisUtils.increment(CacheKey.LOGIN_FAIL_COUNT_BY_ID + "3")).thenReturn(2L);

        String lockMsg = service.recordLoginFailure(3L);
        assertTrue(lockMsg.contains("10 分钟"));
        verify(redisUtils).set(CacheKey.LOGIN_LOCK_BY_ID + "3", "1", 10L, TimeUnit.MINUTES);
    }

    @Test
    void loginPrecheckUsesBasicQueryAndIgnoresUnknownOrDisabled() {
        UserDetailsServiceImpl details = new UserDetailsServiceImpl(mock(UserService.class), mock(RoleService.class),
                mock(UserCacheManager.class), service);
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(0);
        details.prepareLogin("Admin");
        verifyNoInteractions(userRepository, redisUtils);

        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(5);
        when(userRepository.findBasicByUsername("ghost")).thenReturn(Collections.emptyList());
        assertDoesNotThrow(() -> details.prepareLogin(" ghost "));
        verifyNoInteractions(redisUtils);

        when(userRepository.findBasicByUsername("BOB"))
                .thenReturn(Collections.<Object[]>singletonList(new Object[]{9L, "bob"}));
        when(redisUtils.getExpire(CacheKey.LOGIN_LOCK_BY_ID + "9")).thenReturn(120L);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> details.prepareLogin(" BOB "));
        assertTrue(ex.getMessage().contains("2 分钟"));
    }

    @Test
    void clearIsLockedAndUnlockNormalizeUsername() {
        when(configApi.getInt(eq(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT), anyInt())).thenReturn(5);
        when(userRepository.findBasicByUsername("Test"))
                .thenReturn(Collections.<Object[]>singletonList(new Object[]{4L, "test"}));
        when(redisUtils.getExpire(CacheKey.LOGIN_LOCK_BY_ID + "4")).thenReturn(60L);

        assertTrue(service.isLocked(" Test "));
        assertThrows(BadRequestException.class, () -> service.unlock("  "));

        service.unlock(" Test ");
        verify(redisUtils).del(CacheKey.LOGIN_FAIL_COUNT_BY_ID + "4", CacheKey.LOGIN_LOCK_BY_ID + "4",
                CacheKey.LOGIN_FAIL_COUNT + "test", CacheKey.LOGIN_LOCK + "test");
    }

    @Test
    void checkIsLockedAndUnlockIgnoreAccentAliasCollision() {
        when(configApi.getInt(eq(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT), anyInt())).thenReturn(5);
        String alias = "\u00e1dm\u00edn";
        when(userRepository.findBasicByUsername(alias))
                .thenReturn(Collections.<Object[]>singletonList(new Object[]{1L, "admin"}));

        assertNull(service.resolveAccountId(alias));
        assertFalse(service.isLocked(alias));
        assertThrows(BadRequestException.class, () -> service.unlock(alias));
        verifyNoInteractions(redisUtils);
    }
}
