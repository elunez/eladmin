package vip.eladmin.system.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.system.repository.UserRepository;

import java.util.Collections;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link LoginSecurityService} 按「账号 + 来源 IP」隔离的失败计数、临时限制与人工解锁单元测试
 */
@ExtendWith(MockitoExtension.class)
class LoginSecurityServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConfigApi configApi;

    @Mock
    private RedisUtils redisUtils;

    private LoginProperties loginProperties;
    private LoginSecurityService service;

    @BeforeEach
    void setUp() {
        loginProperties = new LoginProperties();
        service = new LoginSecurityService(configApi, redisUtils, userRepository, loginProperties);
    }

    @Test
    void checkNotLockedPassesWhenDisabledOrUnlockedAndThrows429OnlyForLockedSource() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(0);
        service.checkNotLocked("admin", "10.0.0.1");
        verifyNoInteractions(redisUtils);

        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(5);
        String lockKeyA = LoginSecurityService.sourceLockKey("admin", "10.0.0.1");
        String lockKeyB = LoginSecurityService.sourceLockKey("admin", "10.0.0.2");
        when(redisUtils.getExpire(lockKeyA)).thenReturn(61L);
        when(redisUtils.getExpire(lockKeyB)).thenReturn(-2L);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.checkNotLocked(" Admin ", "10.0.0.1"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), ex.getStatus());
        assertTrue(ex.getMessage().contains("2 分钟"));

        assertDoesNotThrow(() -> service.checkNotLocked("admin", "10.0.0.2"));
    }

    @Test
    void recordLoginFailureIsolatesBySourceAndAppliesSameRuleToNonexistentUsername() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(3);
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_LOCK_MINUTES, 10)).thenReturn(15);

        String failKey = LoginSecurityService.sourceFailKey("ghost", "192.168.1.9");
        String lockKey = LoginSecurityService.sourceLockKey("ghost", "192.168.1.9");
        when(redisUtils.increment(failKey)).thenReturn(1L, 3L);

        String firstMsg = service.recordLoginFailure(" Ghost ", "192.168.1.9");
        assertTrue(firstMsg.contains("还可尝试 2 次"));
        verify(redisUtils).expire(failKey, 15L, TimeUnit.MINUTES);

        String thirdMsg = service.recordLoginFailure("ghost", "192.168.1.9");
        assertTrue(thirdMsg.contains("已临时限制 15 分钟"));
        verify(redisUtils).set(lockKey, "1", 15L, TimeUnit.MINUTES);
        verify(redisUtils).del(failKey);
        verifyNoInteractions(userRepository);
    }

    @Test
    void recordLoginFailureFallsBackWhenDisabledOrLockMinutesInvalid() {
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(0);
        assertEquals("登录密码错误", service.recordLoginFailure("test", "10.0.0.3"));
        verifyNoInteractions(redisUtils);

        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, 5)).thenReturn(2);
        when(configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_LOCK_MINUTES, 10)).thenReturn(0);
        String failKey = LoginSecurityService.sourceFailKey("test", "10.0.0.3");
        String lockKey = LoginSecurityService.sourceLockKey("test", "10.0.0.3");
        when(redisUtils.increment(failKey)).thenReturn(2L);

        String lockMsg = service.recordLoginFailure("test", "10.0.0.3");
        assertTrue(lockMsg.contains("10 分钟"));
        verify(redisUtils).set(lockKey, "1", 10L, TimeUnit.MINUTES);
    }

    @Test
    void clearLoginFailureOnlyClearsCurrentSource() {
        String failKey = LoginSecurityService.sourceFailKey("alice", "10.0.0.8");
        String lockKey = LoginSecurityService.sourceLockKey("alice", "10.0.0.8");
        service.clearLoginFailure(" Alice ", "10.0.0.8");
        verify(redisUtils).del(failKey, lockKey);
    }

    @Test
    void isLockedAndUnlockDetectAndClearAllSourceAndLegacyKeys() {
        when(configApi.getInt(eq(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT), anyInt())).thenReturn(5);
        String hash = LoginSecurityService.accountHash("test");
        String srcLockPattern = CacheKey.LOGIN_SOURCE_LOCK + hash + ":*";
        String srcFailPattern = CacheKey.LOGIN_SOURCE_FAIL_COUNT + hash + ":*";
        String srcLockKey = CacheKey.LOGIN_SOURCE_LOCK + hash + ":10.0.0.5";
        String srcFailKey = CacheKey.LOGIN_SOURCE_FAIL_COUNT + hash + ":10.0.0.6";

        when(redisUtils.scan(srcLockPattern)).thenReturn(Collections.singletonList(srcLockKey));
        assertTrue(service.isLocked(" Test "));

        when(userRepository.findBasicByUsername("Test"))
                .thenReturn(Collections.<Object[]>singletonList(new Object[]{4L, "test"}));
        when(redisUtils.scan(srcFailPattern)).thenReturn(Collections.singletonList(srcFailKey));
        when(redisUtils.getExpire(CacheKey.LOGIN_LOCK + "test")).thenReturn(-2L);

        assertThrows(BadRequestException.class, () -> service.unlock("  "));

        service.unlock(" Test ");
        verify(redisUtils).del(srcLockKey, srcFailKey,
                CacheKey.LOGIN_FAIL_COUNT_BY_ID + "4", CacheKey.LOGIN_LOCK_BY_ID + "4",
                CacheKey.LOGIN_FAIL_COUNT + "test", CacheKey.LOGIN_LOCK + "test");
    }

    @Test
    void unlockRejectsUnknownUserWithNoLockRecords() {
        String hash = LoginSecurityService.accountHash("nobody");
        when(userRepository.findBasicByUsername("nobody")).thenReturn(Collections.emptyList());
        when(redisUtils.scan(CacheKey.LOGIN_SOURCE_LOCK + hash + ":*")).thenReturn(Collections.emptyList());
        when(redisUtils.scan(CacheKey.LOGIN_SOURCE_FAIL_COUNT + hash + ":*")).thenReturn(Collections.emptyList());
        when(redisUtils.getExpire(CacheKey.LOGIN_LOCK + "nobody")).thenReturn(-2L);

        assertThrows(BadRequestException.class, () -> service.unlock("nobody"));
    }

    @Test
    void isLockedAndUnlockDoNotMapAccentAliasToCanonicalAccount() {
        when(configApi.getInt(eq(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT), anyInt())).thenReturn(5);
        String alias = "\u00e1dm\u00edn";
        String aliasHash = LoginSecurityService.accountHash(alias);
        when(redisUtils.scan(CacheKey.LOGIN_SOURCE_LOCK + aliasHash + ":*")).thenReturn(Collections.emptyList());
        when(redisUtils.scan(CacheKey.LOGIN_SOURCE_FAIL_COUNT + aliasHash + ":*")).thenReturn(Collections.emptyList());
        when(redisUtils.getExpire(CacheKey.LOGIN_LOCK + alias)).thenReturn(-2L);
        when(userRepository.findBasicByUsername(alias))
                .thenReturn(Collections.<Object[]>singletonList(new Object[]{1L, "admin"}));

        assertFalse(service.isLocked(alias));
        assertThrows(BadRequestException.class, () -> service.unlock(alias));
        verify(redisUtils, never()).del(any(String[].class));
    }

    @Test
    void checkCodeRateLimitUsesConfiguredThresholdAndSupportsDisabling() {
        assertEquals(120, loginProperties.getRateLimit().getCodeCount());
        loginProperties.getRateLimit().setCodeCount(2);
        loginProperties.getRateLimit().setCodePeriod(60);

        String key = LoginSecurityService.codeRateLimitKey("10.0.0.9");
        when(redisUtils.increment(key)).thenReturn(1L, 2L, 3L);
        when(redisUtils.getExpire(key)).thenReturn(50L);

        assertDoesNotThrow(() -> service.checkCodeRateLimit("10.0.0.9"));
        verify(redisUtils).expire(key, 60L, TimeUnit.SECONDS);
        assertDoesNotThrow(() -> service.checkCodeRateLimit("10.0.0.9"));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.checkCodeRateLimit("10.0.0.9"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), ex.getStatus());

        loginProperties.getRateLimit().setCodeCount(0);
        assertDoesNotThrow(() -> service.checkCodeRateLimit("10.0.0.9"));
    }

    @Test
    void loginFailRateLimitTracksFailuresOnlyAndSupportsDisabling() {
        assertEquals(30, loginProperties.getRateLimit().getLoginFailCount());
        loginProperties.getRateLimit().setLoginFailCount(3);
        loginProperties.getRateLimit().setLoginFailPeriod(60);

        String key = LoginSecurityService.loginFailRateLimitKey("10.0.0.12");
        when(redisUtils.increment(key)).thenReturn(1L);
        service.recordLoginSourceFailure("10.0.0.12");
        verify(redisUtils).expire(key, 60L, TimeUnit.SECONDS);

        when(redisUtils.get(key)).thenReturn(2L, 3L);
        assertDoesNotThrow(() -> service.checkLoginFailRateLimit("10.0.0.12"));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.checkLoginFailRateLimit("10.0.0.12"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), ex.getStatus());

        loginProperties.getRateLimit().setLoginFailCount(0);
        assertDoesNotThrow(() -> service.checkLoginFailRateLimit("10.0.0.12"));
    }
}
