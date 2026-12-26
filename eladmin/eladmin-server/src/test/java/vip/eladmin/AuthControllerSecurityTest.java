package vip.eladmin;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.JsonNode;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.properties.RsaProperties;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.GlobalExceptionHandler;
import vip.eladmin.common.utils.JsonUtils;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.RsaUtils;
import vip.eladmin.controller.AuthController;
import vip.eladmin.system.auth.config.CaptchaConfig;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.system.auth.config.SecurityProperties;
import vip.eladmin.system.auth.service.LoginSecurityService;
import vip.eladmin.system.auth.service.OnlineUserService;
import vip.eladmin.system.auth.service.UserDetailsServiceImpl;
import vip.eladmin.system.auth.token.TokenProvider;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.repository.UserRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link AuthController} 可配置来源限流、共享出口正常登录不限流、来源级锁定隔离与防用户名枚举回归测试
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = AuthControllerSecurityTest.TestConfig.class)
class AuthControllerSecurityTest {

    private static RsaUtils.RsaKeyPair keyPair;
    private static String encryptedRightPassword;
    private static String encryptedWrongPassword;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private InMemoryRedisState redisState;

    @Autowired
    private LoginProperties loginProperties;

    private String originalPrivateKey;
    private MockMvc mvc;

    @BeforeAll
    static void initKeys() throws Exception {
        keyPair = RsaUtils.generateKeyPair();
        encryptedRightPassword = RsaUtils.encryptByPublicKey(keyPair.getPublicKey(), "Correct@123");
        encryptedWrongPassword = RsaUtils.encryptByPublicKey(keyPair.getPublicKey(), "Wrong@123");
    }

    @BeforeEach
    void setUp() {
        originalPrivateKey = RsaProperties.privateKey;
        RsaProperties.privateKey = keyPair.getPrivateKey();
        redisState.clear();
        loginProperties.getRateLimit().setCodePeriod(60);
        loginProperties.getRateLimit().setCodeCount(120);
        loginProperties.getRateLimit().setLoginFailPeriod(60);
        loginProperties.getRateLimit().setLoginFailCount(30);
        SecurityContextHolder.clearContext();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @AfterEach
    void tearDown() {
        RsaProperties.privateKey = originalPrivateKey;
        SecurityContextHolder.clearContext();
    }

    @Test
    void sixthFailedAttemptFromSameSourceReturns429WithoutLockingOtherSource() throws Exception {
        for (int i = 1; i <= 5; i++) {
            String uuid = fetchValidCaptchaUuid("10.10.0.100");
            String code = redisState.getString(uuid);
            mvc.perform(post("/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.0.0.10");
                                return req;
                            })
                            .header("X-Forwarded-For", "198.51.100." + i)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("test", encryptedWrongPassword, code, uuid)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("用户名或密码错误"));
        }

        // 同一来源 IP 第 6 次尝试（即使伪造 X-Forwarded-For 且换正确密码）必须返回 HTTP 429
        String uuid6 = fetchValidCaptchaUuid("10.10.0.100");
        String code6 = redisState.getString(uuid6);
        mvc.perform(post("/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.0.0.10");
                            return req;
                        })
                        .header("X-Forwarded-For", "203.0.113.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("test", encryptedRightPassword, code6, uuid6)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));

        // 合法用户从其他来源 IP 使用正确验证码和正确密码登录同一账号不受影响
        String legitUuid = fetchValidCaptchaUuid("10.0.0.20");
        String legitCode = redisState.getString(legitUuid);
        mvc.perform(post("/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.0.0.20");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("test", encryptedRightPassword, legitCode, legitUuid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("Bearer mock-jwt-token"));
    }

    @Test
    void fifthSuccessfulAttemptClearsPreviousFourFailures() throws Exception {
        for (int i = 1; i <= 4; i++) {
            String uuid = fetchValidCaptchaUuid("10.0.4.1");
            String code = redisState.getString(uuid);
            mvc.perform(post("/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.0.4.1");
                                return req;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("test", encryptedWrongPassword, code, uuid)))
                    .andExpect(status().isBadRequest());
        }
        // 第 5 次登录成功应清除前 4 次密码失败计数
        String okUuid = fetchValidCaptchaUuid("10.0.4.1");
        String okCode = redisState.getString(okUuid);
        mvc.perform(post("/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.0.4.1");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("test", encryptedRightPassword, okCode, okUuid)))
                .andExpect(status().isOk());

        // 清零后再次输错 1 次仍返回 400（而非直接触发第 5 次锁定后的 429）
        String retryUuid = fetchValidCaptchaUuid("10.0.4.1");
        String retryCode = redisState.getString(retryUuid);
        mvc.perform(post("/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.0.4.1");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("test", encryptedWrongPassword, retryCode, retryUuid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("用户名或密码错误"));
    }

    @Test
    void existingNonexistentAndDisabledWrongPasswordReturnIdenticalResponses() throws Exception {
        String existingResp = submitWrongLoginAndReadMessage("test", "10.0.1.1", "10.10.1.1");
        String nonexistentResp = submitWrongLoginAndReadMessage("no_such_user_zzz", "10.0.1.2", "10.10.1.2");
        String disabledResp = submitWrongLoginAndReadMessage("disabled", "10.0.1.3", "10.10.1.3");

        assertEquals(existingResp, nonexistentResp);
        assertEquals(existingResp, disabledResp);

        for (int i = 2; i <= 5; i++) {
            submitWrongLoginAndReadMessage("test", "10.0.1.1", "10.10.1.1");
            submitWrongLoginAndReadMessage("no_such_user_zzz", "10.0.1.2", "10.10.1.2");
        }
        String existing429 = submitLoginExpecting429("test", "10.0.1.1");
        String nonexistent429 = submitLoginExpecting429("no_such_user_zzz", "10.0.1.2");
        assertEquals(existing429, nonexistent429);

        // 禁用账号仅在密码校验通过后才提示账号未激活
        String uuid = fetchValidCaptchaUuid("10.0.1.9");
        String code = redisState.getString(uuid);
        mvc.perform(post("/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.0.1.9");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("disabled", encryptedRightPassword, code, uuid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("账号未激活！"));
    }

    @Test
    void configurableRateLimitsProtectCodeAndLoginFailuresWithoutBlockingNormalSharedIpLogins() throws Exception {
        assertEquals(120, loginProperties.getRateLimit().getCodeCount());
        assertEquals(30, loginProperties.getRateLimit().getLoginFailCount());

        // 调整为较小阈值验证配置驱动的取码与登录失败频控行为
        loginProperties.getRateLimit().setCodeCount(5);
        loginProperties.getRateLimit().setLoginFailCount(3);

        for (int i = 1; i <= 5; i++) {
            String uuid = fetchValidCaptchaUuid("10.0.2.1", "198.51.100." + i);
            String code = redisState.getString(uuid);
            assertNotNull(code);
            assertEquals(4, code.length());
        }
        // 第 6 次获取验证码命中单源限流返回 429，伪造 X-Forwarded-For 无法绕过
        mvc.perform(get("/auth/code")
                        .with(req -> {
                            req.setRemoteAddr("10.0.2.1");
                            return req;
                        })
                        .header("X-Forwarded-For", "203.0.113.55"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));

        // 其他来源 IP 仍可正常获取验证码
        mvc.perform(get("/auth/code")
                        .with(req -> {
                            req.setRemoteAddr("10.0.2.2");
                            return req;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.captchaEnabled").value(true));

        // 同一共享出口 IP 连续正常成功登录次数超过 loginFailCount（3 次）时不受限制
        loginProperties.getRateLimit().setCodeCount(20);
        for (int i = 1; i <= 5; i++) {
            String uuid = fetchValidCaptchaUuid("10.0.3.9");
            String code = redisState.getString(uuid);
            mvc.perform(post("/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.0.3.9");
                                return req;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("test", encryptedRightPassword, code, uuid)))
                    .andExpect(status().isOk());
        }

        // 同一来源 IP 连续失败达到 loginFailCount（3 次）后，第 4 次请求直接被拦截返回 429
        for (int i = 1; i <= 3; i++) {
            mvc.perform(post("/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.0.3.1");
                                return req;
                            })
                            .header("X-Forwarded-For", "192.0.2." + i)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("test", encryptedWrongPassword, "bad", "captcha_code:missing")))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.0.3.1");
                            return req;
                        })
                        .header("X-Forwarded-For", "192.0.2.200")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("test", encryptedWrongPassword, "bad", "captcha_code:missing")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));
    }

    private String submitWrongLoginAndReadMessage(String username, String loginIp, String captchaIp) throws Exception {
        String uuid = fetchValidCaptchaUuid(captchaIp);
        String code = redisState.getString(uuid);
        MvcResult result = mvc.perform(post("/auth/login")
                        .with(req -> {
                            req.setRemoteAddr(loginIp);
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(username, encryptedWrongPassword, code, uuid)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode body = JsonUtils.readTree(result.getResponse().getContentAsString());
        return body.get("status").asInt() + ":" + body.get("message").asString();
    }

    private String submitLoginExpecting429(String username, String loginIp) throws Exception {
        MvcResult result = mvc.perform(post("/auth/login")
                        .with(req -> {
                            req.setRemoteAddr(loginIp);
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(username, encryptedWrongPassword, "abcd", "captcha_code:any")))
                .andExpect(status().isTooManyRequests())
                .andReturn();
        JsonNode body = JsonUtils.readTree(result.getResponse().getContentAsString());
        return body.get("status").asInt() + ":" + body.get("message").asString();
    }

    private String fetchValidCaptchaUuid(String remoteAddr) throws Exception {
        return fetchValidCaptchaUuid(remoteAddr, null);
    }

    private String fetchValidCaptchaUuid(String remoteAddr, String forwardedFor) throws Exception {
        MvcResult result = mvc.perform(get("/auth/code")
                        .with(req -> {
                            req.setRemoteAddr(remoteAddr);
                            if (forwardedFor != null) {
                                req.addHeader("X-Forwarded-For", forwardedFor);
                            }
                            return req;
                        }))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = JsonUtils.readTree(result.getResponse().getContentAsString());
        return json.get("uuid").asString();
    }

    private String loginBody(String username, String password, String code, String uuid) {
        Map<String, Object> body = new HashMap<>();
        body.put("username", username);
        body.put("password", password);
        body.put("code", code);
        body.put("uuid", uuid);
        return JsonUtils.toJson(body);
    }

    static class InMemoryRedisState {
        final Map<String, Object> values = new ConcurrentHashMap<>();

        void clear() {
            values.clear();
        }

        String getString(String key) {
            Object val = values.get(key);
            return val == null ? null : String.valueOf(val);
        }
    }

    @Configuration
    @EnableWebMvc
    @Import({AuthController.class, GlobalExceptionHandler.class})
    static class TestConfig {

        @Bean
        InMemoryRedisState redisState() {
            return new InMemoryRedisState();
        }

        @Bean
        RedisUtils redisUtils(InMemoryRedisState state) {
            return new RedisUtils(new RedisTemplate<>()) {
                @Override
                public boolean set(String key, Object value, long time, TimeUnit timeUnit) {
                    state.values.put(key, value);
                    return true;
                }

                @Override
                public boolean expire(String key, long time, TimeUnit timeUnit) {
                    return state.values.containsKey(key);
                }

                @Override
                public Object get(String key) {
                    return state.values.get(key);
                }

                @Override
                public <T> T get(String key, Class<T> clazz) {
                    Object val = state.values.get(key);
                    if (val == null) {
                        return null;
                    }
                    return clazz.isInstance(val) ? clazz.cast(val) : null;
                }

                @Override
                public Long increment(String key) {
                    AtomicLong counter = (AtomicLong) state.values.compute(key, (k, existing) -> {
                        if (existing instanceof AtomicLong) {
                            ((AtomicLong) existing).incrementAndGet();
                            return existing;
                        }
                        return new AtomicLong(1L);
                    });
                    return counter.get();
                }

                @Override
                public long getExpire(Object key) {
                    return key != null && state.values.containsKey(String.valueOf(key)) ? 600L : -2L;
                }

                @Override
                public List<String> scan(String pattern) {
                    String prefix = pattern != null && pattern.endsWith("*")
                            ? pattern.substring(0, pattern.length() - 1) : pattern;
                    List<String> matched = new ArrayList<>();
                    for (String key : state.values.keySet()) {
                        if (prefix == null || key.startsWith(prefix)) {
                            matched.add(key);
                        }
                    }
                    return matched;
                }

                @Override
                public void del(String... keys) {
                    if (keys == null) {
                        return;
                    }
                    for (String key : keys) {
                        if (key != null) {
                            state.values.remove(key);
                        }
                    }
                }
            };
        }

        @Bean
        SecurityProperties securityProperties() {
            SecurityProperties props = new SecurityProperties();
            props.setCodeKey("captcha_code:");
            props.setTokenStartWith("Bearer");
            return props;
        }

        @Bean
        LoginProperties loginProperties() {
            return new LoginProperties();
        }

        @Bean
        CaptchaConfig captchaConfig() {
            return new CaptchaConfig();
        }

        @Bean
        PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }

        @Bean
        ConfigApi configApi() {
            ConfigApi api = mock(ConfigApi.class);
            when(api.getBoolean(anyString(), anyBoolean())).thenAnswer(invocation -> invocation.getArgument(1));
            when(api.getInt(anyString(), anyInt())).thenAnswer(invocation -> invocation.getArgument(1));
            when(api.getValue(SysConfigKeys.ACCOUNT_CAPTCHA_TYPE)).thenReturn(null);
            return api;
        }

        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }

        @Bean
        LoginSecurityService loginSecurityService(ConfigApi configApi, RedisUtils redisUtils,
                                                  UserRepository userRepository, LoginProperties loginProperties) {
            return new LoginSecurityService(configApi, redisUtils, userRepository, loginProperties);
        }

        @Bean
        UserDetailsServiceImpl userDetailsService(PasswordEncoder passwordEncoder) {
            UserDetailsServiceImpl service = mock(UserDetailsServiceImpl.class);
            String encoded = passwordEncoder.encode("Correct@123");

            UserDto activeUser = new UserDto();
            activeUser.setId(2L);
            activeUser.setUsername("test");
            activeUser.setPassword(encoded);
            activeUser.setEnabled(true);
            when(service.loadUserForLogin("test")).thenReturn(new JwtUserDto(activeUser, Collections.emptyList()));

            UserDto disabledUser = new UserDto();
            disabledUser.setId(3L);
            disabledUser.setUsername("disabled");
            disabledUser.setPassword(encoded);
            disabledUser.setEnabled(false);
            when(service.loadUserForLogin("disabled")).thenReturn(new JwtUserDto(disabledUser, Collections.emptyList()));

            when(service.loadUserForLogin("no_such_user_zzz")).thenReturn(null);
            return service;
        }

        @Bean
        TokenProvider tokenProvider() {
            TokenProvider provider = mock(TokenProvider.class);
            when(provider.createToken(any(JwtUserDto.class))).thenReturn("mock-jwt-token");
            return provider;
        }

        @Bean
        OnlineUserService onlineUserService() {
            return mock(OnlineUserService.class);
        }
    }
}
