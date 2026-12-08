package vip.eladmin.system.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vip.eladmin.common.api.TokenAuthApi;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.system.auth.config.SecurityProperties;
import vip.eladmin.system.auth.token.TokenProvider;

/**
 * 令牌校验跨模块 SPI 实现
 */
@Service
@RequiredArgsConstructor
public class TokenAuthApiImpl implements TokenAuthApi {

    private final SecurityProperties securityProperties;
    private final TokenProvider tokenProvider;
    private final OnlineUserService onlineUserService;

    @Override
    public boolean isValidToken(String rawToken) {
        String token = stripPrefix(rawToken);
        if (StringUtils.isBlank(token)) {
            return false;
        }
        String loginKey = tokenProvider.loginKey(token);
        return loginKey != null && onlineUserService.matchesToken(loginKey, token);
    }

    @Override
    public String resolveSessionId(String rawToken) {
        String token = stripPrefix(rawToken);
        if (StringUtils.isBlank(token)) {
            return null;
        }
        try {
            return tokenProvider.getSessionId(token);
        } catch (Exception e) {
            return null;
        }
    }

    private String stripPrefix(String rawToken) {
        if (StringUtils.isBlank(rawToken)) {
            return null;
        }
        String token = rawToken.trim();
        String prefix = securityProperties.getTokenStartWith();
        if (StringUtils.isNotBlank(prefix) && token.startsWith(prefix)) {
            token = token.substring(prefix.length()).trim();
        }
        return token;
    }
}
