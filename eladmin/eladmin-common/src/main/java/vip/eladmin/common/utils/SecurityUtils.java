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
package vip.eladmin.common.utils;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vip.eladmin.common.api.UserApi;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.LoginUser;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 获取当前登录的用户
 * @author Zheng Jie
 * @date 2019-01-17
 */
@Slf4j
@Component
public class SecurityUtils {

    public static String header;

    public static String tokenStartWith;

    @Value("${jwt.header}")
    public void setHeader(String header) {
        SecurityUtils.header = header;
    }

    @Value("${jwt.token-start-with}")
    public void setTokenStartWith(String tokenStartWith) {
        SecurityUtils.tokenStartWith = tokenStartWith;
    }

    /**
     * 获取当前登录的用户
     * @return UserDetails
     */
    public static UserDetails getCurrentUser() {
        UserDetailsService userDetailsService = SpringBeanHolder.getBean(UserDetailsService.class);
        return userDetailsService.loadUserByUsername(getCurrentUsername());
    }

    /**
     * 获取当前登录用户上下文（供各业务模块免依赖 system 模块获取当前用户信息）
     *
     * @return 当前登录用户上下文
     */
    public static LoginUser getLoginUser() {
        Authentication authentication = getAuthenticatedContext();
        Object principal = authentication.getPrincipal();
        if (principal instanceof LoginUser) {
            return (LoginUser) principal;
        }
        UserApi userApi = SpringBeanHolder.getBean(UserApi.class);
        LoginUser loginUser = userApi.getByUsername(getCurrentUsername());
        if (loginUser == null) {
            throw new BadRequestException(HttpStatus.UNAUTHORIZED, "当前登录状态过期");
        }
        return loginUser;
    }

    /**
     * 获取当前登录用户的所属部门 ID
     *
     * @return 部门 ID
     */
    public static Long getCurrentDeptId() {
        return getLoginUser().getDeptId();
    }

    /**
     * 判断当前登录用户是否为超级管理员
     *
     * @return 为超级管理员返回 true
     */
    public static boolean isAdmin() {
        return Boolean.TRUE.equals(getLoginUser().getIsAdmin());
    }

    /**
     * 获取用户ID
     * @return 系统用户ID
     */
    public static Long getCurrentUserId() {
        Authentication authentication = getAuthenticatedContext();
        Object credentials = authentication.getCredentials();
        if (credentials instanceof String && StringUtils.isNotBlank((String) credentials)) {
            return getCurrentUserId((String) credentials);
        }
        throw new BadRequestException(HttpStatus.UNAUTHORIZED, "当前登录状态过期");
    }

    /**
     * 获取用户ID（仅用于已验签的 Token）
     * @param token JWT 令牌
     * @return 系统用户ID
     */
    public static Long getCurrentUserId(String token) {
        if (StringUtils.isBlank(token)) {
            throw new BadRequestException(HttpStatus.UNAUTHORIZED, "当前登录状态过期");
        }
        JWT jwt = JWTUtil.parseToken(token);
        Object userId = jwt.getPayload("userId");
        if (userId == null) {
            throw new BadRequestException(HttpStatus.UNAUTHORIZED, "当前登录状态过期");
        }
        return Long.valueOf(userId.toString());
    }

    /**
     * 获取系统用户名称
     *
     * @return 系统用户名称
     */
    public static String getCurrentUsername() {
        return getAuthenticatedContext().getName();
    }

    /**
     * 获取系统用户名称（仅用于已验签的 Token）
     *
     * @param token JWT 令牌
     * @return 系统用户名称
     */
    public static String getCurrentUsername(String token) {
        if (StringUtils.isBlank(token)) {
            throw new BadRequestException(HttpStatus.UNAUTHORIZED, "当前登录状态过期");
        }
        JWT jwt = JWTUtil.parseToken(token);
        Object sub = jwt.getPayload("sub");
        if (sub == null) {
            throw new BadRequestException(HttpStatus.UNAUTHORIZED, "当前登录状态过期");
        }
        return sub.toString();
    }

    /**
     * 获取当前已认证会话的 Token，优先从 SecurityContext 获取已验签令牌
     * @return 令牌字符串，不存在时返回 null
     */
    public static String getToken() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                && authentication.getCredentials() instanceof String) {
            return (String) authentication.getCredentials();
        }
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        String bearerToken = request.getHeader(header);
        if (StringUtils.isNotBlank(bearerToken) && StringUtils.isNotBlank(tokenStartWith)
                && bearerToken.startsWith(tokenStartWith)) {
            return bearerToken.substring(tokenStartWith.length()).trim();
        }
        log.debug("非法Token");
        return null;
    }

    /**
     * 从 SecurityContextHolder 获取已通过 Spring Security 认证的上下文
     */
    private static Authentication getAuthenticatedContext() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new BadRequestException(HttpStatus.UNAUTHORIZED, "当前登录状态过期");
        }
        return authentication;
    }
}
