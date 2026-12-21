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
package vip.eladmin.controller;

import cn.hutool.core.util.IdUtil;
import com.wf.captcha.base.Captcha;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import vip.eladmin.common.annotation.rest.AnonymousDeleteMapping;
import vip.eladmin.common.annotation.rest.AnonymousGetMapping;
import vip.eladmin.common.annotation.rest.AnonymousPostMapping;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.properties.RsaProperties;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.LoginLogEvent;
import vip.eladmin.system.auth.config.CaptchaConfig;
import vip.eladmin.system.auth.config.LoginCodeEnum;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.system.auth.config.SecurityProperties;
import vip.eladmin.system.auth.token.TokenProvider;
import vip.eladmin.system.auth.service.LoginSecurityService;
import vip.eladmin.system.auth.service.UserDetailsServiceImpl;
import vip.eladmin.system.model.req.AuthUserDto;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.auth.service.OnlineUserService;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.common.utils.RsaUtils;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.SecurityUtils;
import vip.eladmin.common.utils.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.Timestamp;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * @author Zheng Jie
 * @date 2018-11-23
 * 授权、根据token获取用户详细信息
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "系统：系统授权接口")
public class AuthController {
    private static final String INVALID_CREDENTIALS_MESSAGE = "用户名或密码错误";
    private static final String DUMMY_PASSWORD_HASH = new BCryptPasswordEncoder().encode(IdUtil.fastSimpleUUID());

    private final SecurityProperties properties;
    private final RedisUtils redisUtils;
    private final OnlineUserService onlineUserService;
    private final TokenProvider tokenProvider;
    private final LoginProperties loginProperties;
    private final CaptchaConfig captchaConfig;
    private final PasswordEncoder passwordEncoder;
    private final UserDetailsServiceImpl userDetailsService;
    private final ConfigApi configApi;
    private final LoginSecurityService loginSecurityService;
    private final ApplicationEventPublisher eventPublisher;

    @Operation(summary = "登录授权")
    @AnonymousPostMapping(value = "/login")
    public ResponseEntity<Object> login(@Validated @RequestBody AuthUserDto authUser, HttpServletRequest request) throws Exception {
        String username = authUser.getUsername() == null ? null : authUser.getUsername().trim();
        String requestIp = StringUtils.getIp(request);
        String sourceIp = StringUtils.getRemoteIp(request);
        String browser = StringUtils.getBrowser(request);
        String os = StringUtils.getOs(request);
        // 单来源 IP 失败频控前置拦截（仅统计失败请求，不影响共享出口下的正常登录；超限直接返回 HTTP 429）
        loginSecurityService.checkLoginFailRateLimit(sourceIp);
        String auditFailureMessage = null;
        try {
            // 先按「用户名 + 直连来源 IP」校验临时限制，存在与不存在用户名统一返回 HTTP 429
            loginSecurityService.checkNotLocked(username, sourceIp);
            boolean captchaEnabled = configApi.getBoolean(SysConfigKeys.ACCOUNT_CAPTCHA_ENABLED, true);
            if (captchaEnabled) {
                // 校验验证码键前缀，防止匿名请求删除任意 Redis 键
                String captchaKey = authUser.getUuid();
                String codeKeyPrefix = properties.getCodeKey();
                if (StringUtils.isBlank(captchaKey) || StringUtils.isBlank(codeKeyPrefix)
                        || !captchaKey.startsWith(codeKeyPrefix)
                        || captchaKey.length() <= codeKeyPrefix.length()) {
                    throw new BadRequestException("验证码不存在或已过期");
                }
                // 查询验证码
                String code = redisUtils.get(captchaKey, String.class);
                // 清除验证码
                redisUtils.del(captchaKey);
                if (StringUtils.isBlank(code)) {
                    throw new BadRequestException("验证码不存在或已过期");
                }
                if (StringUtils.isBlank(authUser.getCode()) || !authUser.getCode().equalsIgnoreCase(code)) {
                    throw new BadRequestException("验证码错误");
                }
            }
            // 在查询用户及解密前检查密文长度
            if (authUser.getPassword().length() > 4096) {
                throw new BadRequestException("密码长度超出限制");
            }
            String password;
            try {
                password = RsaUtils.decryptByPrivateKey(RsaProperties.privateKey, authUser.getPassword());
            } catch (Exception e) {
                throw new BadRequestException("密码解密失败，请刷新页面后重试");
            }
            // 加载待校验用户：不存在或密码错误统一返回相同提示并执行等量 BCrypt 校验，消除用户名与状态枚举
            JwtUserDto jwtUser = userDetailsService.loadUserForLogin(username);
            if (jwtUser == null) {
                passwordEncoder.matches(password, DUMMY_PASSWORD_HASH);
                String failureNote = loginSecurityService.recordLoginFailure(username, sourceIp);
                auditFailureMessage = "用户不存在（" + failureNote + "）";
                throw new BadRequestException(INVALID_CREDENTIALS_MESSAGE);
            }
            if (!passwordEncoder.matches(password, jwtUser.getPassword())) {
                auditFailureMessage = loginSecurityService.recordLoginFailure(username, sourceIp);
                throw new BadRequestException(INVALID_CREDENTIALS_MESSAGE);
            }
            if (!Boolean.TRUE.equals(jwtUser.getUser().getEnabled())) {
                throw new BadRequestException("账号未激活！");
            }
            username = jwtUser.getUsername();
            loginSecurityService.clearLoginFailure(username, sourceIp);
            Authentication authentication = new UsernamePasswordAuthenticationToken(jwtUser, null, jwtUser.getAuthorities());
            SecurityContextHolder.getContext().setAuthentication(authentication);
            // 生成令牌
            String token = tokenProvider.createToken(jwtUser);
            // 返回 token 与 用户信息
            Map<String, Object> authInfo = new HashMap<>(2);
            authInfo.put("token", properties.getTokenStartWith() + token);
            authInfo.put("user", userInfo(jwtUser));
            if (configApi.getBoolean(SysConfigKeys.ACCOUNT_SINGLE_LOGIN, loginProperties.isSingleLogin())) {
                // 踢掉之前已经登录的token
                onlineUserService.kickOutForUsername(jwtUser.getUsername());
            }
            // 保存在线信息
            onlineUserService.save(jwtUser, token, request);
            publishLoginLog(jwtUser.getUsername(), true, "登录成功", requestIp, browser, os);
            // 返回登录信息
            return ResponseEntity.ok(authInfo);
        } catch (Exception e) {
            if (!isTooManyRequests(e)) {
                loginSecurityService.recordLoginSourceFailure(sourceIp);
            }
            String message = StringUtils.isNotBlank(auditFailureMessage)
                    ? auditFailureMessage
                    : (StringUtils.isNotBlank(e.getMessage()) ? e.getMessage() : "登录失败");
            publishLoginLog(username, false, message, requestIp, browser, os);
            throw e;
        }
    }

    private boolean isTooManyRequests(Exception e) {
        return e instanceof BadRequestException
                && Integer.valueOf(HttpStatus.TOO_MANY_REQUESTS.value()).equals(((BadRequestException) e).getStatus());
    }

    private void publishLoginLog(String username, boolean status, String msg,
                                 String requestIp, String browser, String os) {
        try {
            eventPublisher.publishEvent(LoginLogEvent.builder()
                    .username(username)
                    .status(status)
                    .msg(msg)
                    .requestIp(requestIp)
                    .browser(browser)
                    .os(os)
                    .createTime(new Timestamp(System.currentTimeMillis()))
                    .build());
        } catch (Exception ex) {
            log.warn("发布登录日志事件失败，username={}", username, ex);
        }
    }

    @Operation(summary = "获取用户信息")
    @GetMapping(value = "/info")
    public ResponseEntity<Map<String, Object>> getUserInfo() {
        JwtUserDto jwtUser = (JwtUserDto) SecurityUtils.getCurrentUser();
        return ResponseEntity.ok(userInfo(jwtUser));
    }

    private Map<String, Object> userInfo(JwtUserDto principal) {
        UserDto user = principal.getUser();
        Map<String, Object> profile = new HashMap<>();
        profile.put("id", user.getId());
        profile.put("username", user.getUsername());
        profile.put("nickName", user.getNickName());
        profile.put("gender", user.getGender());
        profile.put("phone", user.getPhone());
        profile.put("email", user.getEmail());
        profile.put("avatarName", user.getAvatarName());
        profile.put("pwdResetTime", user.getPwdResetTime());
        Set<String> roleCodes = principal.getRoles();
        Set<String> permissions = principal.getPermissions();
        profile.put("isAdmin", principal.isSuperAdmin());
        profile.put("dept", Collections.singletonMap("name", user.getDept() == null ? "" : user.getDept().getName()));

        Map<String, Object> info = new HashMap<>();
        info.put("user", profile);
        info.put("roles", roleCodes);
        info.put("permissions", permissions);
        info.put("authorities", principal.getAuthorities());
        return info;
    }

    @Operation(summary = "获取验证码")
    @AnonymousGetMapping(value = "/code")
    public ResponseEntity<Object> getCode(HttpServletRequest request) {
        loginSecurityService.checkCodeRateLimit(StringUtils.getRemoteIp(request));
        boolean captchaEnabled = configApi.getBoolean(SysConfigKeys.ACCOUNT_CAPTCHA_ENABLED, true);
        if (!captchaEnabled) {
            return ResponseEntity.ok(Collections.singletonMap("captchaEnabled", false));
        }
        // 获取运算的结果
        LoginCodeEnum captchaType = resolveCaptchaType();
        Captcha captcha = captchaConfig.getCaptcha(captchaType);
        String uuid = properties.getCodeKey() + IdUtil.simpleUUID();
        //当验证码类型为 arithmetic时且长度 >= 2 时，captcha.text()的结果有几率为浮点型
        String captchaValue = captcha.text();
        if (captchaType == LoginCodeEnum.ARITHMETIC && captchaValue.contains(".")) {
            captchaValue = captchaValue.split("\\.")[0];
        }
        // 保存
        int defaultExpiration = captchaConfig.getExpiration() == null ? 2 : captchaConfig.getExpiration().intValue();
        int configuredExpiration = configApi.getInt(SysConfigKeys.ACCOUNT_CAPTCHA_EXPIRATION, defaultExpiration);
        int expiration = configuredExpiration > 0 ? configuredExpiration : defaultExpiration;
        redisUtils.set(uuid, captchaValue, expiration, TimeUnit.MINUTES);
        // 验证码信息
        Map<String, Object> imgResult = new HashMap<>(3);
        imgResult.put("captchaEnabled", true);
        imgResult.put("img", captcha.toBase64());
        imgResult.put("uuid", uuid);
        return ResponseEntity.ok(imgResult);
    }

    private LoginCodeEnum resolveCaptchaType() {
        String configured = configApi.getValue(SysConfigKeys.ACCOUNT_CAPTCHA_TYPE);
        if (configured == null) {
            return captchaConfig.getCodeType() != null ? captchaConfig.getCodeType() : LoginCodeEnum.SPEC;
        }
        if (StringUtils.isBlank(configured)) {
            return LoginCodeEnum.SPEC;
        }
        try {
            return LoginCodeEnum.valueOf(configured.trim().replace('-', '_').toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.warn("无效的登录验证码类型配置 [{}]，已默认回退为字符验证码（spec）", configured);
            return LoginCodeEnum.SPEC;
        }
    }

    @Operation(summary = "退出登录")
    @AnonymousDeleteMapping(value = "/logout")
    public ResponseEntity<Object> logout(HttpServletRequest request) {
        onlineUserService.logout(tokenProvider.getToken(request));
        return new ResponseEntity<>(HttpStatus.OK);
    }
}
