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
package vip.eladmin.system.auth.token;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.GenericFilterBean;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.auth.service.OnlineUserService;
import vip.eladmin.system.model.resp.JwtUserDto;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;

/**
 * 令牌认证过滤器，校验在线会话、用户 ID 绑定及启用状态并自动续期
 *
 * @author /
 */
@Slf4j
public class TokenFilter extends GenericFilterBean {

    private final TokenProvider tokenProvider;
    private final OnlineUserService onlineUserService;
    private final ObjectProvider<UserDetailsService> userDetailsServiceProvider;

    public TokenFilter(TokenProvider tokenProvider, OnlineUserService onlineUserService,
                       ObjectProvider<UserDetailsService> userDetailsServiceProvider) {
        this.tokenProvider = tokenProvider;
        this.onlineUserService = onlineUserService;
        this.userDetailsServiceProvider = userDetailsServiceProvider;
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain)
            throws IOException, ServletException {
        String token = tokenProvider.getToken((HttpServletRequest) servletRequest);
        String loginKey = tokenProvider.loginKey(token);
        if (loginKey != null && onlineUserService.matchesToken(loginKey, token)) {
            BindingCheckResult checkResult = verifyTokenUserBinding(token);
            if (checkResult == BindingCheckResult.VALID) {
                tokenProvider.checkRenewal(loginKey);
                Authentication authentication = tokenProvider.getAuthentication(token);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else if (checkResult == BindingCheckResult.INVALID_SESSION) {
                onlineUserService.logout(token);
            }
        }
        filterChain.doFilter(servletRequest, servletResponse);
    }

    /**
     * 校验 JWT 中的 userId 与当前用户名对应用户的真实 ID 及启用状态是否一致
     */
    private BindingCheckResult verifyTokenUserBinding(String token) {
        Claims claims;
        try {
            claims = tokenProvider.getClaims(token);
        } catch (JwtException | IllegalArgumentException e) {
            return BindingCheckResult.INVALID_SESSION;
        }
        String username = claims == null ? null : claims.getSubject();
        Long tokenUserId = tokenProvider.getUserId(claims);
        if (!StringUtils.hasText(username) || tokenUserId == null) {
            return BindingCheckResult.INVALID_SESSION;
        }
        UserDetailsService userDetailsService = userDetailsServiceProvider == null
                ? null : userDetailsServiceProvider.getIfAvailable();
        if (userDetailsService == null) {
            log.warn("未获取到 UserDetailsService，拒绝校验令牌用户绑定");
            return BindingCheckResult.SYSTEM_ERROR;
        }
        UserDetails userDetails;
        try {
            userDetails = userDetailsService.loadUserByUsername(username);
        } catch (BadRequestException | AuthenticationException e) {
            return BindingCheckResult.INVALID_SESSION;
        } catch (RuntimeException e) {
            log.warn("校验令牌用户绑定失败", e);
            return BindingCheckResult.SYSTEM_ERROR;
        }
        if (!(userDetails instanceof JwtUserDto)) {
            return BindingCheckResult.INVALID_SESSION;
        }
        JwtUserDto jwtUser = (JwtUserDto) userDetails;
        if (jwtUser.getUser() == null
                || !Boolean.TRUE.equals(jwtUser.getUser().getEnabled())
                || !tokenUserId.equals(jwtUser.getUser().getId())) {
            return BindingCheckResult.INVALID_SESSION;
        }
        return BindingCheckResult.VALID;
    }

    private enum BindingCheckResult {
        VALID,
        INVALID_SESSION,
        SYSTEM_ERROR
    }
}
