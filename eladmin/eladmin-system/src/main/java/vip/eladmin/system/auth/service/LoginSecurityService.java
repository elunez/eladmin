package vip.eladmin.system.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * 登录安全防护服务：基于系统参数与 Redis 提供连续失败次数计数、临时锁定与人工解锁能力
 */
@Service
@RequiredArgsConstructor
public class LoginSecurityService {

    private static final int DEFAULT_MAX_FAIL_COUNT = 5;
    private static final int DEFAULT_LOCK_MINUTES = 10;

    private final ConfigApi configApi;
    private final RedisUtils redisUtils;

    /**
     * 检查目标账号当前是否处于登录锁定状态
     *
     * @param username 登录用户名
     */
    public void checkNotLocked(String username) {
        int maxFailCount = getMaxFailCount();
        String normalized = normalizeUsername(username);
        if (maxFailCount <= 0 || normalized == null) {
            return;
        }
        String lockKey = CacheKey.LOGIN_LOCK + normalized;
        if (redisUtils.hasKey(lockKey)) {
            long ttlSeconds = redisUtils.getExpire(lockKey);
            int lockMinutes = getLockMinutes();
            long remainingMinutes = ttlSeconds > 0 ? Math.max(1L, (ttlSeconds + 59L) / 60L) : lockMinutes;
            throw new BadRequestException("账号已被临时锁定，请 " + remainingMinutes + " 分钟后再试");
        }
    }

    /**
     * 记录一次密码校验失败，并在达到阈值后自动锁定账号
     *
     * @param username 登录用户名
     * @return 面向登录接口与登录日志的中文提示消息
     */
    public String recordLoginFailure(String username) {
        int maxFailCount = getMaxFailCount();
        String normalized = normalizeUsername(username);
        if (maxFailCount <= 0 || normalized == null) {
            return "登录密码错误";
        }
        int lockMinutes = getLockMinutes();
        String failKey = CacheKey.LOGIN_FAIL_COUNT + normalized;
        Long incremented = redisUtils.increment(failKey);
        long failCount = incremented == null ? 1L : incremented;
        redisUtils.expire(failKey, lockMinutes, TimeUnit.MINUTES);

        if (failCount >= maxFailCount) {
            redisUtils.set(CacheKey.LOGIN_LOCK + normalized, "1", lockMinutes, TimeUnit.MINUTES);
            redisUtils.del(failKey);
            return "登录失败次数已达上限（" + maxFailCount + " 次），账号已临时锁定 " + lockMinutes + " 分钟";
        }
        long remainingAttempts = maxFailCount - failCount;
        return "登录密码错误，连续失败 " + maxFailCount + " 次将锁定账号，还可尝试 " + remainingAttempts + " 次";
    }

    /**
     * 登录成功或管理员解锁时清理失败计数与锁定状态
     *
     * @param username 登录用户名
     */
    public void clearLoginFailure(String username) {
        String normalized = normalizeUsername(username);
        if (normalized == null) {
            return;
        }
        redisUtils.del(CacheKey.LOGIN_FAIL_COUNT + normalized, CacheKey.LOGIN_LOCK + normalized);
    }

    /**
     * 判断账号当前是否处于临时锁定状态（仅用于后台日志列表标记展示）
     *
     * @param username 登录用户名
     * @return true 已锁定，false 未锁定
     */
    public boolean isLocked(String username) {
        String normalized = normalizeUsername(username);
        if (getMaxFailCount() <= 0 || normalized == null) {
            return false;
        }
        return redisUtils.hasKey(CacheKey.LOGIN_LOCK + normalized);
    }

    /**
     * 管理员手动解锁指定账号
     *
     * @param username 登录用户名
     */
    public void unlock(String username) {
        if (StringUtils.isBlank(username)) {
            throw new BadRequestException("用户名不能为空");
        }
        clearLoginFailure(username);
    }

    private int getMaxFailCount() {
        int configured = configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, DEFAULT_MAX_FAIL_COUNT);
        return Math.max(configured, 0);
    }

    private int getLockMinutes() {
        int configured = configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_LOCK_MINUTES, DEFAULT_LOCK_MINUTES);
        return configured > 0 ? configured : DEFAULT_LOCK_MINUTES;
    }

    private String normalizeUsername(String username) {
        if (StringUtils.isBlank(username)) {
            return null;
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
