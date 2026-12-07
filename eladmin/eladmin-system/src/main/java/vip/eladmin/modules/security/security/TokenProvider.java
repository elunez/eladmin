/*
 *  Copyright 2019-2025 Zheng Jie
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package vip.eladmin.modules.security.security;

import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.core.util.IdUtil;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.exception.BadRequestException;
import vip.eladmin.modules.security.config.SecurityProperties;
import vip.eladmin.modules.security.service.dto.JwtUserDto;
import vip.eladmin.utils.RedisUtils;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import javax.servlet.http.HttpServletRequest;
import java.security.Key;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * JWT 令牌签发、验签、会话键管理与自动续期核心组件
 *
 * @author /
 */
@Slf4j
@Component
public class TokenProvider implements InitializingBean {

    private Key signingKey;
    private JwtParser jwtParser;
    private final RedisUtils redisUtils;
    private final SecurityProperties properties;
    public static final String AUTHORITIES_UID_KEY = "userId";
    private static final Pattern SESSION_ID = Pattern.compile("[0-9a-f]{64}:[0-9a-f]{32}");

    public TokenProvider(SecurityProperties properties, RedisUtils redisUtils) {
        this.properties = properties;
        this.redisUtils = redisUtils;
    }

    @Override
    public void afterPropertiesSet() {
        String secret = properties.getBase64Secret();
        if (!StringUtils.hasText(secret)) {
            throw new IllegalStateException("Configure JWT_BASE64_SECRET with a Base64-encoded random key of at least 64 bytes");
        }
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(secret);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT_BASE64_SECRET must be valid Base64", e);
        }
        if (keyBytes.length < 64) {
            throw new IllegalStateException("JWT_BASE64_SECRET must decode to at least 64 bytes for HS512");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        // 初始化 JwtParser
        jwtParser = Jwts.parserBuilder()
                .setSigningKey(signingKey) // 使用预生成的签名密钥
                .build();
    }

    /**
     * 创建Token 设置永不过期，
     * Token 的时间有效性转到Redis 维护
     *
     * @param user /
     * @return /
     */
    public String createToken(JwtUserDto user) {
        // 设置参数
        Map<String, Object> claims = new HashMap<>(6);
        // 设置用户ID
        claims.put(AUTHORITIES_UID_KEY, user.getUser().getId());
        // 直接调用 Jwts.builder() 创建新实例
        return Jwts.builder()
                // 设置自定义 Claims
                .setClaims(claims)
                .setId(IdUtil.simpleUUID())
                // 设置主题
                .setSubject(user.getUsername())
                // 使用预生成的签名密钥和算法签名
                .signWith(signingKey, SignatureAlgorithm.HS512)
                .compact();
    }

    /**
     * 依据Token 获取鉴权信息
     *
     * @param token /
     * @return /
     */
    Authentication getAuthentication(String token) {
        Claims claims = getClaims(token);
        User principal = new User(claims.getSubject(), "******", new ArrayList<>());
        return new UsernamePasswordAuthenticationToken(principal, token, new ArrayList<>());
    }

    /**
     * 校验签名并解析 JWT Claims 载荷
     */
    public Claims getClaims(String token) {
        return jwtParser
                .parseClaimsJws(token)
                .getBody();
    }

    /**
     * 检查在线会话剩余有效期，临近过期阈值时自动续期
     */
    public void checkRenewal(String loginKey) {
        long ttl = redisUtils.getExpire(loginKey);
        if (ttl >= 0 && ttl * 1000 <= properties.getDetect()) {
            redisUtils.expire(loginKey, ttl * 1000 + properties.getRenew(), TimeUnit.MILLISECONDS);
        }
    }

    /**
     * 从 HTTP 请求头中提取去除前缀后的裸 JWT 字符串
     */
    public String getToken(HttpServletRequest request) {
        String requestHeader = request.getHeader(properties.getHeader());
        String prefix = properties.getTokenStartWith();
        return requestHeader != null && requestHeader.startsWith(prefix) ? requestHeader.substring(prefix.length()) : null;
    }

    /**
     * 根据合法 Token 计算其在 Redis 中对应的完整会话键
     */
    public String loginKey(String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        try {
            return sessionKeyPrefix() + getSessionId(token);
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * 从已验签 Token 中派生会话唯一标识（sha256(username):jti）
     */
    public String getSessionId(String token) {
        Claims claims = getClaims(token);
        String username = claims.getSubject();
        if (!StringUtils.hasText(username)) {
            throw new IllegalArgumentException("会话缺少用户名");
        }
        String sessionId = userSessionSegment(username) + claims.getId();
        if (!SESSION_ID.matcher(sessionId).matches()) {
            throw new IllegalArgumentException("无效的会话标识");
        }
        return sessionId;
    }

    /**
     * 校验会话标识格式并拼装完整 Redis 会话键
     */
    public String sessionKey(String sessionId) {
        if (sessionId == null || !SESSION_ID.matcher(sessionId).matches()) {
            throw new BadRequestException("无效的会话标识");
        }
        return sessionKeyPrefix() + sessionId;
    }

    /**
     * 获取全局在线会话 Redis 键空间前缀
     */
    public String sessionKeyPrefix() {
        // 使用独立的键空间，升级前的会话只随原有效期过期。
        return "online_session:v2:" + properties.getOnlineKey();
    }

    /**
     * 获取指定用户专属的在线会话 Redis 键前缀
     */
    public String sessionKeyPrefix(String username) {
        return sessionKeyPrefix() + userSessionSegment(username);
    }

    private String userSessionSegment(String username) {
        return DigestUtil.sha256Hex(username) + ":";
    }
}
