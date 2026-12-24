package vip.eladmin.system.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.system.repository.UserRepository;

import java.util.List;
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
    private final UserRepository userRepository;

    /**
     * 在密码解密与完整权限加载前，按用户名轻量定位账号并检查锁定状态；未开启锁定或账号不存在时直接放行。
     *
     * @param username 登录提交的用户名
     */
    public void checkNotLockedByUsername(String username) {
        if (getMaxFailCount() <= 0 || StringUtils.isBlank(username)) {
            return;
        }
        BasicAccount account = resolveBasicAccount(username.trim());
        if (account != null) {
            checkNotLocked(account.id, account.username);
        }
    }

    /**
     * 检查目标账号当前是否处于登录锁定状态，已锁定时提示剩余时间。
     *
     * @param userId   账号 ID
     * @param username 账号登记的用户名，用于兼容旧版锁定记录
     */
    public void checkNotLocked(Long userId, String username) {
        if (getMaxFailCount() <= 0) {
            return;
        }
        long ttlSeconds = getLockTtl(userId, username);
        if (ttlSeconds >= 0) {
            long remainingMinutes = Math.max(1L, (ttlSeconds + 59L) / 60L);
            throw new BadRequestException("账号已被临时锁定，请 " + remainingMinutes + " 分钟后再试");
        }
    }

    /**
     * 记录一次密码校验失败，并在达到阈值后自动锁定账号。
     * 同一账号的不同用户名输入统一按账号 ID 累计。
     *
     * @param userId 账号 ID
     * @return 面向登录接口与登录日志的中文提示消息
     */
    public String recordLoginFailure(Long userId) {
        int maxFailCount = getMaxFailCount();
        if (maxFailCount <= 0) {
            return "登录密码错误";
        }
        int lockMinutes = getLockMinutes();
        String failKey = CacheKey.LOGIN_FAIL_COUNT_BY_ID + userId;
        Long incremented = redisUtils.increment(failKey);
        long failCount = incremented == null ? 1L : incremented;
        redisUtils.expire(failKey, lockMinutes, TimeUnit.MINUTES);

        if (failCount >= maxFailCount) {
            redisUtils.set(CacheKey.LOGIN_LOCK_BY_ID + userId, "1", lockMinutes, TimeUnit.MINUTES);
            redisUtils.del(failKey);
            return "登录失败次数已达上限（" + maxFailCount + " 次），账号已临时锁定 " + lockMinutes + " 分钟";
        }
        long remainingAttempts = maxFailCount - failCount;
        return "登录密码错误，连续失败 " + maxFailCount + " 次将锁定账号，还可尝试 " + remainingAttempts + " 次";
    }

    /**
     * 登录成功或管理员解锁时清理失败计数与锁定状态，同时清理对应的旧版键。
     *
     * @param userId   账号 ID
     * @param username 账号登记的用户名
     */
    public void clearLoginFailure(Long userId, String username) {
        if (StringUtils.isNotBlank(username)) {
            String oldKey = username.trim().toLowerCase(Locale.ROOT);
            redisUtils.del(CacheKey.LOGIN_FAIL_COUNT_BY_ID + userId, CacheKey.LOGIN_LOCK_BY_ID + userId,
                    CacheKey.LOGIN_FAIL_COUNT + oldKey, CacheKey.LOGIN_LOCK + oldKey);
            return;
        }
        redisUtils.del(CacheKey.LOGIN_FAIL_COUNT_BY_ID + userId, CacheKey.LOGIN_LOCK_BY_ID + userId);
    }

    /**
     * 判断账号当前是否处于临时锁定状态，用于后台登录日志列表。
     *
     * @param username 日志中的用户名
     * @return true 已锁定，false 未锁定或账号不存在
     */
    public boolean isLocked(String username) {
        if (getMaxFailCount() <= 0 || StringUtils.isBlank(username)) {
            return false;
        }
        BasicAccount account = resolveBasicAccount(username.trim());
        return account != null && getLockTtl(account.id, account.username) >= 0;
    }

    /**
     * 管理员手动解锁指定账号，先用用户名查出实际账号再清除锁定。
     *
     * @param username 待解锁的用户名
     */
    public void unlock(String username) {
        if (StringUtils.isBlank(username)) {
            throw new BadRequestException("用户名不能为空");
        }
        BasicAccount account = resolveBasicAccount(username.trim());
        if (account == null) {
            throw new BadRequestException("用户不存在");
        }
        clearLoginFailure(account.id, account.username);
    }

    private BasicAccount resolveBasicAccount(String trimmedUsername) {
        List<Object[]> rows = userRepository.findBasicByUsername(trimmedUsername);
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        Object[] row = rows.get(0);
        if (row == null || row.length < 2 || !(row[0] instanceof Number) || row[1] == null) {
            return null;
        }
        String canonicalUsername = String.valueOf(row[1]);
        // 拒绝仅凭数据库重音/全角不敏感排序规则匹配到的别名，防止锁定校验与解锁误映射到规范账号
        String normalizedRequest = UserCacheManager.normalizeUsernameKey(trimmedUsername);
        if (normalizedRequest == null
                || !normalizedRequest.equals(UserCacheManager.normalizeUsernameKey(canonicalUsername))) {
            return null;
        }
        return new BasicAccount(((Number) row[0]).longValue(), canonicalUsername);
    }

    private long getLockTtl(Long userId, String username) {
        long ttl = redisUtils.getExpire(CacheKey.LOGIN_LOCK_BY_ID + userId);
        if (ttl >= 0 || StringUtils.isBlank(username)) {
            return ttl;
        }
        // 存量锁定仍按原有效期生效。
        return redisUtils.getExpire(CacheKey.LOGIN_LOCK + username.trim().toLowerCase(Locale.ROOT));
    }

    private static final class BasicAccount {
        private final Long id;
        private final String username;

        private BasicAccount(Long id, String username) {
            this.id = id;
            this.username = username;
        }
    }

    private int getMaxFailCount() {
        int configured = configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_MAX_FAIL_COUNT, DEFAULT_MAX_FAIL_COUNT);
        return Math.max(configured, 0);
    }

    private int getLockMinutes() {
        int configured = configApi.getInt(SysConfigKeys.ACCOUNT_LOGIN_LOCK_MINUTES, DEFAULT_LOCK_MINUTES);
        return configured > 0 ? configured : DEFAULT_LOCK_MINUTES;
    }
}
