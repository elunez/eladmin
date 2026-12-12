package vip.eladmin.system.auth.service;

import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vip.eladmin.common.api.TokenAuthApi;
import vip.eladmin.common.api.WebSocketAuthApi;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.auth.token.TokenProvider;

import java.time.Duration;
import java.util.Collections;

/**
 * 发放绑定在线会话的一次性凭据，避免把登录 Token 放进 WebSocket 请求地址。
 */
@Service
@RequiredArgsConstructor
public class WebSocketTicketService implements WebSocketAuthApi {

    private static final String TICKET_PREFIX = "websocket::ticket:";
    // 在 Redis 中原子取出并删除凭据，避免并发握手使用同一张凭据。
    private static final RedisScript<String> TAKE_TICKET = new DefaultRedisScript<>(
            "local ticket = redis.call('GET', KEYS[1]); " +
                    "if ticket then redis.call('DEL', KEYS[1]); end; return ticket", String.class);

    private final StringRedisTemplate redisTemplate;
    private final RedisUtils redisUtils;
    private final TokenAuthApi tokenAuthApi;
    private final TokenProvider tokenProvider;

    @Override
    public String issueTicket(String token, String channel) {
        if (channel == null || !channel.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new BadRequestException("无效的 WebSocket 通道");
        }
        Long userId = tokenAuthApi.resolveUserId(token);
        String sessionId = tokenAuthApi.resolveSessionId(token);
        if (userId == null || sessionId == null) {
            throw new BadRequestException(HttpStatus.UNAUTHORIZED, "登录会话已失效");
        }
        String ticket = IdUtil.simpleUUID();
        redisTemplate.opsForValue().set(TICKET_PREFIX + ticket,
                channel + "|" + sessionId + "|" + userId, Duration.ofSeconds(30));
        return ticket;
    }

    @Override
    public Connection consumeTicket(String ticket, String channel) {
        if (ticket == null || !ticket.matches("[a-f0-9]{32}")) {
            return null;
        }
        String value = redisTemplate.execute(TAKE_TICKET, Collections.singletonList(TICKET_PREFIX + ticket));
        if (value == null) {
            return null;
        }
        String[] parts = value.split("\\|", 3);
        if (parts.length != 3 || !parts[0].equals(channel) || !isSessionActive(parts[1])) {
            return null;
        }
        return new Connection(parts[1], Long.valueOf(parts[2]));
    }

    @Override
    public boolean isSessionActive(String sessionId) {
        return sessionId != null && redisUtils.hasKey(tokenProvider.sessionKey(sessionId));
    }
}
