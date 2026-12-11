package vip.eladmin.system.auth.service;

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
    private ConfigApi configApi;

    @Mock
    private RedisUtils redisUtils;

    private LoginSecurityService service;

    @BeforeEach
    void setUp() {
        service = new LoginSecurityService(configApi, redisUtils);
    }

    @Test
    void checkNotLockedPassesWhenUnlockedOrDisabled() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(0);
        service.checkNotLocked("Admin");
        verifyNoInteractions(redisUtils);

        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(5);
        when(redisUtils.hasKey(CacheKey.LOGIN_LOCK + "admin")).thenReturn(false);
        assertDoesNotThrow(() -> service.checkNotLocked(" Admin "));
    }

    @Test
    void checkNotLockedThrowsWithRoundedUpMinutesWhenLocked() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(5);
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_LOCK_MINUTES, 10)).thenReturn(10);
        when(redisUtils.hasKey(CacheKey.LOGIN_LOCK + "admin")).thenReturn(true);
        when(redisUtils.getExpire(CacheKey.LOGIN_LOCK + "admin")).thenReturn(61L);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.checkNotLocked("Admin"));
        assertTrue(ex.getMessage().contains("2 分钟"));
    }

    @Test
    void recordLoginFailureIncrementsThenLocksOnThreshold() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(3);
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_LOCK_MINUTES, 10)).thenReturn(15);

        when(redisUtils.increment(CacheKey.LOGIN_FAIL_COUNT + "alice")).thenReturn(1L, 3L);

        String firstMsg = service.recordLoginFailure(" Alice ");
        assertTrue(firstMsg.contains("还可尝试 2 次"));
        verify(redisUtils).expire(CacheKey.LOGIN_FAIL_COUNT + "alice", 15L, TimeUnit.MINUTES);

        String thirdMsg = service.recordLoginFailure("ALICE");
        assertTrue(thirdMsg.contains("已临时锁定 15 分钟"));
        verify(redisUtils).set(CacheKey.LOGIN_LOCK + "alice", "1", 15L, TimeUnit.MINUTES);
        verify(redisUtils).del(CacheKey.LOGIN_FAIL_COUNT + "alice");
    }

    @Test
    void recordLoginFailureFallsBackWhenLockMinutesInvalidOrDisabled() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(0);
        assertEquals("登录密码错误", service.recordLoginFailure("bob"));
        verifyNoInteractions(redisUtils);

        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(2);
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_LOCK_MINUTES, 10)).thenReturn(0);
        when(redisUtils.increment(CacheKey.LOGIN_FAIL_COUNT + "bob")).thenReturn(2L);

        String lockMsg = service.recordLoginFailure("bob");
        assertTrue(lockMsg.contains("10 分钟"));
        verify(redisUtils).set(CacheKey.LOGIN_LOCK + "bob", "1", 10L, TimeUnit.MINUTES);
    }

    @Test
    void clearIsLockedAndUnlockNormalizeUsername() {
        when(configApi.getInt(eq(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT), anyInt())).thenReturn(5);
        when(redisUtils.hasKey(CacheKey.LOGIN_LOCK + "test")).thenReturn(true);

        assertTrue(service.isLocked(" Test "));
        assertThrows(BadRequestException.class, () -> service.unlock("  "));

        service.unlock(" Test ");
        verify(redisUtils).del(CacheKey.LOGIN_FAIL_COUNT + "test", CacheKey.LOGIN_LOCK + "test");
    }
}
