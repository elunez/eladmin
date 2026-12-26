package vip.eladmin.system.auth.service;

import net.dreamlu.mica.ip2region.core.Ip2regionSearcher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisKeyCommands;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.system.auth.config.SecurityProperties;
import vip.eladmin.system.auth.token.TokenProvider;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.model.resp.OnlineSession;

import java.util.Collections;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OnlineUserServiceTest {

    @Mock private SecurityProperties properties;
    @Mock private TokenProvider tokenProvider;
    @Mock private RedisUtils redis;
    @Mock private UserCacheManager userCacheManager;
    @InjectMocks private OnlineUserService sessions;

    @Test
    void kickOutReportsFailedRedisScan() {
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        RedisConnection connection = mock(RedisConnection.class);
        when(factory.getConnection()).thenReturn(connection);
        RuntimeException failure = new IllegalStateException("scan interrupted");
        RedisKeyCommands commands = mock(RedisKeyCommands.class);
        when(connection.keyCommands()).thenReturn(commands);
        when(commands.scan(any(ScanOptions.class))).thenThrow(failure);
        RedisTemplate<Object, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        OnlineUserService service = new OnlineUserService(properties, tokenProvider, new RedisUtils(template), userCacheManager);
        when(tokenProvider.sessionKeyPrefix("test")).thenReturn("sessions:test:");

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> service.kickOutForUsername("test"));
        assertSame(failure, error.getCause());
        verify(connection).close();
    }

    @Test
    void revokesSessionSavedAfterPasswordChange() {
        UserDto user = new UserDto();
        user.setId(7L);
        user.setUsername("test");
        JwtUserDto principal = new JwtUserDto(user, Collections.emptyList());
        when(tokenProvider.getSessionId("token")).thenReturn("sid");
        when(tokenProvider.sessionKey("sid")).thenReturn("session");
        when(properties.getTokenValidityInSeconds()).thenReturn(60000L);
        when(redis.set(eq("session"), any(OnlineSession.class), eq(60000L), eq(TimeUnit.MILLISECONDS))).thenReturn(true);
        when(userCacheManager.isCurrent(principal)).thenReturn(false);

        Object original = ReflectionTestUtils.getField(StringUtils.class, "ipSearcher");
        try {
            ReflectionTestUtils.setField(StringUtils.class, "ipSearcher", mock(Ip2regionSearcher.class));
            assertThrows(BadRequestException.class, () -> sessions.save(principal, "token", new MockHttpServletRequest()));
        } finally {
            ReflectionTestUtils.setField(StringUtils.class, "ipSearcher", original);
        }
        InOrder order = inOrder(redis, userCacheManager);
        order.verify(redis).set(eq("session"), any(OnlineSession.class), eq(60000L), eq(TimeUnit.MILLISECONDS));
        order.verify(userCacheManager).isCurrent(principal);
        order.verify(redis).del("session");
    }
}
