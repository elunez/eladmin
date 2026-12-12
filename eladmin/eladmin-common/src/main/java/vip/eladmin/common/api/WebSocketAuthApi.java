package vip.eladmin.common.api;

import lombok.Value;

/**
 * WebSocket 握手凭据与在线会话校验，供公共推送模块调用。
 */
public interface WebSocketAuthApi {

    String issueTicket(String token, String channel);

    Connection consumeTicket(String ticket, String channel);

    boolean isSessionActive(String sessionId);

    @Value
    class Connection {
        String sessionId;
        Long userId;
    }
}
