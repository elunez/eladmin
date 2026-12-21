package vip.eladmin;

import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.AuthorityConfig;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.exception.GlobalExceptionHandler;
import vip.eladmin.system.auth.config.CaptchaConfig;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.system.auth.config.SecurityProperties;
import vip.eladmin.system.auth.config.SpringSecurityConfig;
import vip.eladmin.controller.AuthController;
import vip.eladmin.system.auth.service.LoginSecurityService;
import vip.eladmin.system.auth.service.OnlineUserService;
import vip.eladmin.system.auth.service.UserDetailsServiceImpl;
import vip.eladmin.system.controller.UserController;
import vip.eladmin.system.service.AuthorizationService;
import vip.eladmin.system.service.UserService;
import vip.eladmin.system.service.VerifyService;
import vip.eladmin.common.utils.FileUtil;
import vip.eladmin.common.utils.RedisUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import vip.eladmin.system.auth.token.JwtAccessDeniedHandler;
import vip.eladmin.system.auth.token.JwtAuthenticationEntryPoint;
import vip.eladmin.system.auth.token.TokenProvider;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.model.resp.UserDto;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = SecurityResponseHeadersTest.TestConfiguration.class)
class SecurityResponseHeadersTest {

    private static final String TEST_TOKEN = "test-token";
    private static final String TEST_SESSION = "test-session";

    @Autowired
    private WebApplicationContext context;

    @MockitoBean(name = "el")
    private AuthorityConfig authority;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private AuthorizationService authorizationService;

    @MockitoBean
    private VerifyService verifyService;

    @TempDir
    Path tempDir;

    private MockMvc mvc;

    @BeforeEach
    void configureMvc() {
        when(authority.check("user:resetPwd")).thenReturn(true);
        when(userService.resetPwd(Collections.singleton(1L))).thenReturn(Collections.emptyList());
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    @Test
    void failedLoginIncludesSecurityHeaders() throws Exception {
        assertDefaults(mvc.perform(post("/auth/login").secure(true)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"fixture\",\"password\":\"fixture\",\"uuid\":\"test-captcha\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("验证码不存在或已过期")));
    }

    @Test
    void authenticationEntryPointIncludesSecurityHeaders() throws Exception {
        assertDefaults(mvc.perform(get("/auth/info").secure(true))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401)));
    }

    @Test
    void handledExceptionIncludesSecurityHeaders() throws Exception {
        assertDefaults(mvc.perform(get("/test/error").secure(true).header(HttpHeaders.AUTHORIZATION, TEST_TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("测试错误")));
    }

    @Test
    void downloadKeepsAttachmentAndSecurityHeaders() throws Exception {
        byte[] data = "download fixture".getBytes(StandardCharsets.UTF_8);
        Path download = tempDir.resolve("download.txt");
        Files.write(download, data);

        assertDefaults(mvc.perform(get("/test/download").secure(true).header(HttpHeaders.AUTHORIZATION, TEST_TOKEN)
                        .characterEncoding("UTF-8")
                        .requestAttr("download", download))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''download.txt"))
                .andExpect(content().bytes(data)));
    }

    @Test
    void passwordResetKeepsItsExplicitNoStorePolicyAndOtherSecurityHeaders() throws Exception {
        mvc.perform(put("/api/users/resetPwd").secure(true).header(HttpHeaders.AUTHORIZATION, TEST_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content("[1]"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"))
                .andExpect(header().stringValues(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().string(HttpHeaders.PRAGMA, "no-cache"))
                .andExpect(header().string(HttpHeaders.EXPIRES, "0"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    private void assertDefaults(ResultActions result) throws Exception {
        result.andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string(HttpHeaders.PRAGMA, "no-cache"))
                .andExpect(header().string(HttpHeaders.EXPIRES, "0"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Strict-Transport-Security"))
                .andExpect(header().doesNotExist("X-Frame-Options"));
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SpringSecurityConfig.class, AuthController.class, UserController.class, JwtAuthenticationEntryPoint.class,
            JwtAccessDeniedHandler.class, GlobalExceptionHandler.class, TestEndpoints.class})
    static class TestConfiguration {
        @Bean
        CorsFilter corsFilter() {
            return new CorsFilter(new UrlBasedCorsConfigurationSource());
        }

        @Bean
        TokenProvider tokenProvider() {
            TokenProvider provider = mock(TokenProvider.class);
            Claims claims = Jwts.claims()
                    .subject("fixture")
                    .add(TokenProvider.AUTHORITIES_UID_KEY, 1L)
                    .build();
            when(provider.getToken(any(HttpServletRequest.class)))
                    .thenAnswer(call -> call.<HttpServletRequest>getArgument(0).getHeader(HttpHeaders.AUTHORIZATION));
            when(provider.loginKey(TEST_TOKEN)).thenReturn(TEST_SESSION);
            when(provider.getClaims(TEST_TOKEN)).thenReturn(claims);
            when(provider.getUserId(claims)).thenReturn(1L);
            when(provider.getAuthentication(TEST_TOKEN)).thenReturn(
                    new UsernamePasswordAuthenticationToken("fixture", null, AuthorityUtils.NO_AUTHORITIES));
            return provider;
        }

        @Bean
        OnlineUserService onlineUserService() {
            OnlineUserService service = mock(OnlineUserService.class);
            when(service.matchesToken(TEST_SESSION, TEST_TOKEN)).thenReturn(true);
            return service;
        }

        @Bean
        RedisUtils redisUtils() {
            return mock(RedisUtils.class);
        }

        @Bean
        UserDetailsServiceImpl userDetailsService() {
            UserDetailsServiceImpl service = mock(UserDetailsServiceImpl.class);
            UserDto userDto = new UserDto();
            userDto.setId(1L);
            userDto.setUsername("fixture");
            userDto.setEnabled(true);
            when(service.loadUserByUsername("fixture"))
                    .thenReturn(new JwtUserDto(userDto, Collections.emptyList()));
            return service;
        }

        @Bean
        SecurityProperties securityProperties() {
            return new SecurityProperties();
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
        ConfigApi configApi() {
            ConfigApi api = mock(ConfigApi.class);
            when(api.getBoolean(anyString(), anyBoolean())).thenAnswer(invocation -> invocation.getArgument(1));
            when(api.getInt(anyString(), anyInt())).thenAnswer(invocation -> invocation.getArgument(1));
            when(api.getValue(anyString(), anyString())).thenAnswer(invocation -> invocation.getArgument(1));
            return api;
        }

        @Bean
        LoginSecurityService loginSecurityService() {
            return mock(LoginSecurityService.class);
        }
    }

    @RestController
    static class TestEndpoints {
        @GetMapping("/test/error")
        void error() {
            throw new BadRequestException("测试错误");
        }

        @GetMapping("/test/download")
        void download(HttpServletRequest request, HttpServletResponse response) {
            Path file = (Path) request.getAttribute("download");
            FileUtil.downloadFile(request, response, file.toFile(), false);
        }

    }
}
