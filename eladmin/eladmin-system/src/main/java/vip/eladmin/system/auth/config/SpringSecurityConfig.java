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
package vip.eladmin.system.auth.config;

import lombok.RequiredArgsConstructor;
import vip.eladmin.system.auth.token.JwtAccessDeniedHandler;
import vip.eladmin.system.auth.token.JwtAuthenticationEntryPoint;
import vip.eladmin.system.auth.token.TokenConfigurer;
import vip.eladmin.system.auth.token.TokenProvider;
import vip.eladmin.system.auth.service.OnlineUserService;
import vip.eladmin.common.utils.AnonTagUtils;
import vip.eladmin.common.enums.RequestMethodEnum;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.core.GrantedAuthorityDefaults;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.HeaderWriterFilter;
import org.springframework.web.filter.CorsFilter;
import java.util.*;

/**
 * @author Zheng Jie
 */
@Configuration
@RequiredArgsConstructor
@EnableMethodSecurity(securedEnabled = true)
public class SpringSecurityConfig {

    private final TokenProvider tokenProvider;
    private final CorsFilter corsFilter;
    private final JwtAuthenticationEntryPoint authenticationErrorHandler;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;
    private final ApplicationContext applicationContext;
    private final OnlineUserService onlineUserService;
    private final ObjectProvider<UserDetailsService> userDetailsServiceProvider;

    @Bean
    GrantedAuthorityDefaults grantedAuthorityDefaults() {
        // 去除 ROLE_ 前缀
        return new GrantedAuthorityDefaults("");
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BoundedBCryptPasswordEncoder();
    }

    @Bean
    protected SecurityFilterChain filterChain(HttpSecurity httpSecurity) throws Exception {
        // 获取匿名标记
        Map<String, Set<String>> anonymousUrls = AnonTagUtils.getAnonymousUrl(applicationContext);
        return httpSecurity
                // 禁用 CSRF
                .csrf(AbstractHttpConfigurer::disable)
                .addFilter(corsFilter)
                // 授权异常
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(authenticationErrorHandler)
                        .accessDeniedHandler(jwtAccessDeniedHandler)
                )
                .headers(headers -> {
                    headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::disable);
                    // CVE-2026-22732：在应用提交响应前写入默认安全头。
                    headers.addObjectPostProcessor(new ObjectPostProcessor<HeaderWriterFilter>() {
                        @Override
                        public <O extends HeaderWriterFilter> O postProcess(O filter) {
                            filter.setShouldWriteHeadersEagerly(true);
                            return filter;
                        }
                    });
                })
                // 不创建会话
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    // 静态资源等等
                    auth.requestMatchers(
                                    HttpMethod.GET,
                                    "/*.html",
                                    "/**/*.html",
                                    "/**/*.css",
                                    "/**/*.js",
                                    "/webSocket/**"
                            ).permitAll()
                            // OpenAPI 3 / Knife4j 接口文档
                            .requestMatchers(
                                    "/doc.html",
                                    "/swagger-ui.html",
                                    "/swagger-ui/**",
                                    "/swagger-resources/**",
                                    "/webjars/**",
                                    "/v3/api-docs/**"
                            ).permitAll()
                            // 文件
                            .requestMatchers("/avatar/**", "/file/**").permitAll()
                            // 阿里巴巴 druid
                            .requestMatchers("/druid/**").permitAll()
                            // 放行OPTIONS请求
                            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                    // 自定义匿名访问所有url放行：允许匿名和带Token访问，细腻化到每个 Request 类型
                    permitAnonymous(auth, HttpMethod.GET, anonymousUrls.get(RequestMethodEnum.GET.getType()));
                    permitAnonymous(auth, HttpMethod.POST, anonymousUrls.get(RequestMethodEnum.POST.getType()));
                    permitAnonymous(auth, HttpMethod.PUT, anonymousUrls.get(RequestMethodEnum.PUT.getType()));
                    permitAnonymous(auth, HttpMethod.PATCH, anonymousUrls.get(RequestMethodEnum.PATCH.getType()));
                    permitAnonymous(auth, HttpMethod.DELETE, anonymousUrls.get(RequestMethodEnum.DELETE.getType()));
                    permitAnonymous(auth, null, anonymousUrls.get(RequestMethodEnum.ALL.getType()));
                    // 所有请求都需要认证
                    auth.anyRequest().authenticated();
                })
                .with(securityConfigurerAdapter(), Customizer.withDefaults())
                .build();
    }

    private void permitAnonymous(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth,
                                 HttpMethod method, Set<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return;
        }
        String[] patterns = urls.toArray(new String[0]);
        if (method == null) {
            auth.requestMatchers(patterns).permitAll();
        } else {
            auth.requestMatchers(method, patterns).permitAll();
        }
    }

    private TokenConfigurer securityConfigurerAdapter() {
        return new TokenConfigurer(tokenProvider, onlineUserService, userDetailsServiceProvider);
    }
}
