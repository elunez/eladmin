package vip.eladmin.common.api;

/**
 * 令牌校验跨模块 SPI 接口（定义在 eladmin-common，由 eladmin-system 实现）
 */
public interface TokenAuthApi {

    /**
     * 校验令牌是否有效（支持带前缀或裸 Token）
     *
     * @param rawToken 令牌字符串
     * @return 有效且对应在线会话时返回 true
     */
    boolean isValidToken(String rawToken);

    /**
     * 从合法令牌中解析在线会话唯一标识
     *
     * @param rawToken 令牌字符串
     * @return 会话标识，非法令牌返回 null
     */
    String resolveSessionId(String rawToken);

    /**
     * 从合法且仍处于在线状态的令牌中解析用户 ID
     *
     * @param rawToken 令牌字符串
     * @return 用户 ID，无效或已下线返回 null
     */
    default Long resolveUserId(String rawToken) {
        return null;
    }

    /**
     * 从合法且仍处于在线状态的令牌中解析用户名
     *
     * @param rawToken 令牌字符串
     * @return 用户名，无效或已下线返回 null
     */
    default String resolveUsername(String rawToken) {
        return null;
    }
}
