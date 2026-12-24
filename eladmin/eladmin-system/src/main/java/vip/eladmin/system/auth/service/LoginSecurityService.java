package vip.eladmin.system.auth.service;

import cn.hutool.crypto.digest.DigestUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.system.repository.UserRepository;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 登录安全防护服务：基于系统参数与 Redis 提供按「账号 + 来源 IP」隔离的连续失败计数、临时限制与人工解锁能力
 */
@Service
@RequiredArgsConstructor
public class LoginSecurityService {

    private static final int DEFAULT_MAX_FAIL_COUNT = 5;
    private static final int DEFAULT_LOCK_MINUTES = 10;
    private static final int DEFAULT_RATE_LIMIT_PERIOD_SECONDS = 60;
    private static final String UNKNOWN_SOURCE = "unknown";

    private final ConfigApi configApi;
    private final RedisUtils redisUtils;
    private final UserRepository userRepository;
    private final LoginProperties loginProperties;

    /**
     * 校验单个直连来源 IP 获取图形验证码的频率，超限时返回 HTTP 429。
     * 通过 {@code login.rate-limit.code-count} 与 {@code code-period} 配置，次数设为 0 表示关闭。
     *
     * @param sourceIp 直连来源 IP
     */
    public void checkCodeRateLimit(String sourceIp) {
        LoginProperties.RateLimit rateLimit = getRateLimitConfig();
        if (rateLimit.getCodeCount() <= 0) {
            return;
        }
        int period = rateLimit.getCodePeriod() > 0 ? rateLimit.getCodePeriod() : DEFAULT_RATE_LIMIT_PERIOD_SECONDS;
        String key = codeRateLimitKey(sourceIp);
        Long incremented = redisUtils.increment(key);
        long count = incremented == null ? 1L : incremented;
        if (count == 1L || redisUtils.getExpire(key) < 0) {
            redisUtils.expire(key, period, TimeUnit.SECONDS);
        }
        if (count > rateLimit.getCodeCount()) {
            throw new BadRequestException(HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁，请稍后再试");
        }
    }

    /**
     * 校验单个直连来源 IP 的登录失败频控状态（仅统计失败请求，正常登录成功不消耗额度），超限时返回 HTTP 429。
     * 通过 {@code login.rate-limit.login-fail-count} 与 {@code login-fail-period} 配置，次数设为 0 表示关闭。
     *
     * @param sourceIp 直连来源 IP
     */
    public void checkLoginFailRateLimit(String sourceIp) {
        LoginProperties.RateLimit rateLimit = getRateLimitConfig();
        if (rateLimit.getLoginFailCount() <= 0) {
            return;
        }
        long failCount = parseCount(redisUtils.get(loginFailRateLimitKey(sourceIp)));
        if (failCount >= rateLimit.getLoginFailCount()) {
            throw new BadRequestException(HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁，请稍后再试");
        }
    }

    /**
     * 记录一次来自指定直连来源 IP 的登录失败（含验证码错误、凭据错误等），用于拦截单源高频试探与撞库。
     *
     * @param sourceIp 直连来源 IP
     */
    public void recordLoginSourceFailure(String sourceIp) {
        LoginProperties.RateLimit rateLimit = getRateLimitConfig();
        if (rateLimit.getLoginFailCount() <= 0) {
            return;
        }
        int period = rateLimit.getLoginFailPeriod() > 0
                ? rateLimit.getLoginFailPeriod() : DEFAULT_RATE_LIMIT_PERIOD_SECONDS;
        String key = loginFailRateLimitKey(sourceIp);
        Long incremented = redisUtils.increment(key);
        long count = incremented == null ? 1L : incremented;
        if (count == 1L || redisUtils.getExpire(key) < 0) {
            redisUtils.expire(key, period, TimeUnit.SECONDS);
        }
    }

    /**
     * 检查当前来源 IP 对目标用户名的登录尝试是否已被临时限制，命中的返回 HTTP 429。
     * 对存在与不存在的用户名执行完全一致的键查询与响应文案，防止用户名枚举与跨源锁号 DoS。
     *
     * @param username 登录提交的用户名
     * @param sourceIp 直连来源 IP
     */
    public void checkNotLocked(String username, String sourceIp) {
        if (getMaxFailCount() <= 0 || StringUtils.isBlank(username)) {
            return;
        }
        long ttlSeconds = redisUtils.getExpire(sourceLockKey(username, sourceIp));
        if (ttlSeconds >= 0) {
            long remainingMinutes = Math.max(1L, (ttlSeconds + 59L) / 60L);
            throw new BadRequestException(HttpStatus.TOO_MANY_REQUESTS,
                    "登录尝试过于频繁，请 " + remainingMinutes + " 分钟后再试");
        }
    }

    /**
     * 按「用户名 + 来源 IP」记录一次登录失败，并在达到阈值后临时限制该来源 IP 的后续登录尝试。
     * 返回值仅供后台登录日志审计记录，不对匿名客户端直接暴露账号存在性或剩余次数。
     *
     * @param username 登录提交的用户名
     * @param sourceIp 直连来源 IP
     * @return 面向后台登录日志的中文审计消息
     */
    public String recordLoginFailure(String username, String sourceIp) {
        int maxFailCount = getMaxFailCount();
        if (maxFailCount <= 0 || StringUtils.isBlank(username)) {
            return "登录密码错误";
        }
        int lockMinutes = getLockMinutes();
        String failKey = sourceFailKey(username, sourceIp);
        Long incremented = redisUtils.increment(failKey);
        long failCount = incremented == null ? 1L : incremented;
        redisUtils.expire(failKey, lockMinutes, TimeUnit.MINUTES);

        if (failCount >= maxFailCount) {
            redisUtils.set(sourceLockKey(username, sourceIp), "1", lockMinutes, TimeUnit.MINUTES);
            redisUtils.del(failKey);
            return "当前来源连续登录失败已达上限（" + maxFailCount + " 次），已临时限制 " + lockMinutes + " 分钟";
        }
        long remainingAttempts = maxFailCount - failCount;
        return "登录密码错误，当前来源还可尝试 " + remainingAttempts + " 次";
    }

    /**
     * 登录成功时仅清理当前来源 IP 的失败计数与限制标记，不解除其他异常来源的限制。
     *
     * @param username 账号用户名
     * @param sourceIp 直连来源 IP
     */
    public void clearLoginFailure(String username, String sourceIp) {
        if (StringUtils.isBlank(username)) {
            return;
        }
        redisUtils.del(sourceFailKey(username, sourceIp), sourceLockKey(username, sourceIp));
    }

    /**
     * 判断账号当前是否存在活跃的来源限制或旧版锁定记录，用于后台登录日志列表展示。
     *
     * @param username 日志中的用户名
     * @return true 存在锁定，false 未锁定
     */
    public boolean isLocked(String username) {
        if (getMaxFailCount() <= 0 || StringUtils.isBlank(username)) {
            return false;
        }
        String trimmed = username.trim();
        String normalized = normalizeUsername(trimmed);
        if (hasActiveSourceLock(accountHash(normalized))) {
            return true;
        }
        BasicAccount account = resolveBasicAccount(trimmed);
        if (account != null) {
            String canonical = normalizeUsername(account.username);
            if (!canonical.equals(normalized) && hasActiveSourceLock(accountHash(canonical))) {
                return true;
            }
            return getLegacyLockTtl(account.id, account.username) >= 0;
        }
        return redisUtils.getExpire(CacheKey.LOGIN_LOCK + normalized) >= 0;
    }

    /**
     * 管理员手动解锁指定账号：清除该账号名下全部来源维度的限制与失败计数，并兼容清理旧版锁定键。
     *
     * @param username 待解锁的用户名
     */
    public void unlock(String username) {
        if (StringUtils.isBlank(username)) {
            throw new BadRequestException("用户名不能为空");
        }
        String trimmed = username.trim();
        String normalized = normalizeUsername(trimmed);
        BasicAccount account = resolveBasicAccount(trimmed);

        Set<String> keysToDelete = new LinkedHashSet<>();
        collectSourceKeys(keysToDelete, accountHash(normalized));
        boolean hasLegacyUsernameLock = redisUtils.getExpire(CacheKey.LOGIN_LOCK + normalized) >= 0;

        if (account == null) {
            if (keysToDelete.isEmpty() && !hasLegacyUsernameLock) {
                throw new BadRequestException("用户不存在");
            }
            keysToDelete.add(CacheKey.LOGIN_FAIL_COUNT + normalized);
            keysToDelete.add(CacheKey.LOGIN_LOCK + normalized);
            redisUtils.del(keysToDelete.toArray(new String[0]));
            return;
        }

        String canonical = normalizeUsername(account.username);
        if (!canonical.equals(normalized)) {
            collectSourceKeys(keysToDelete, accountHash(canonical));
            keysToDelete.add(CacheKey.LOGIN_FAIL_COUNT + canonical);
            keysToDelete.add(CacheKey.LOGIN_LOCK + canonical);
        }
        keysToDelete.add(CacheKey.LOGIN_FAIL_COUNT_BY_ID + account.id);
        keysToDelete.add(CacheKey.LOGIN_LOCK_BY_ID + account.id);
        keysToDelete.add(CacheKey.LOGIN_FAIL_COUNT + normalized);
        keysToDelete.add(CacheKey.LOGIN_LOCK + normalized);
        redisUtils.del(keysToDelete.toArray(new String[0]));
    }

    private boolean hasActiveSourceLock(String accountHash) {
        List<String> lockKeys = redisUtils.scan(CacheKey.LOGIN_SOURCE_LOCK + accountHash + ":*");
        return lockKeys != null && !lockKeys.isEmpty();
    }

    private void collectSourceKeys(Set<String> target, String accountHash) {
        List<String> lockKeys = redisUtils.scan(CacheKey.LOGIN_SOURCE_LOCK + accountHash + ":*");
        if (lockKeys != null) {
            target.addAll(lockKeys);
        }
        List<String> failKeys = redisUtils.scan(CacheKey.LOGIN_SOURCE_FAIL_COUNT + accountHash + ":*");
        if (failKeys != null) {
            target.addAll(failKeys);
        }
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
        // 拒绝仅凭数据库重音/全角不敏感排序规则匹配到的别名，防止锁定状态查询与解锁误映射到规范账号
        if (!normalizeUsername(canonicalUsername).equals(normalizeUsername(trimmedUsername))) {
            return null;
        }
        return new BasicAccount(((Number) row[0]).longValue(), canonicalUsername);
    }

    private long getLegacyLockTtl(Long userId, String username) {
        long ttl = redisUtils.getExpire(CacheKey.LOGIN_LOCK_BY_ID + userId);
        if (ttl >= 0 || StringUtils.isBlank(username)) {
            return ttl;
        }
        return redisUtils.getExpire(CacheKey.LOGIN_LOCK + normalizeUsername(username));
    }

    static String sourceFailKey(String username, String sourceIp) {
        return CacheKey.LOGIN_SOURCE_FAIL_COUNT + accountHash(normalizeUsername(username)) + ":" + normalizeSourceIp(sourceIp);
    }

    static String sourceLockKey(String username, String sourceIp) {
        return CacheKey.LOGIN_SOURCE_LOCK + accountHash(normalizeUsername(username)) + ":" + normalizeSourceIp(sourceIp);
    }

    static String codeRateLimitKey(String sourceIp) {
        return CacheKey.AUTH_CODE_RATE_LIMIT + normalizeSourceIp(sourceIp);
    }

    static String loginFailRateLimitKey(String sourceIp) {
        return CacheKey.AUTH_LOGIN_FAIL_RATE_LIMIT + normalizeSourceIp(sourceIp);
    }

    private LoginProperties.RateLimit getRateLimitConfig() {
        if (loginProperties == null || loginProperties.getRateLimit() == null) {
            return new LoginProperties.RateLimit();
        }
        return loginProperties.getRateLimit();
    }

    private static long parseCount(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    static String accountHash(String normalizedUsername) {
        return DigestUtil.sha256Hex(normalizedUsername);
    }

    private static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    static String normalizeSourceIp(String sourceIp) {
        if (StringUtils.isBlank(sourceIp)) {
            return UNKNOWN_SOURCE;
        }
        String trimmed = sourceIp.trim().toLowerCase(Locale.ROOT);
        StringBuilder safe = new StringBuilder(trimmed.length());
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if ((ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || ch == '.' || ch == ':' || ch == '-' || ch == '_') {
                safe.append(ch);
            } else {
                safe.append('_');
            }
        }
        return safe.length() == 0 ? UNKNOWN_SOURCE : safe.toString();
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
