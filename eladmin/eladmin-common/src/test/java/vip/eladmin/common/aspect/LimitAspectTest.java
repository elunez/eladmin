package vip.eladmin.common.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vip.eladmin.common.annotation.Limit;
import vip.eladmin.common.enums.LimitType;
import vip.eladmin.common.exception.BadRequestException;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * {@link LimitAspect} 按来源 IP 隔离、防转发头伪造与 HTTP 429 响应单元测试
 */
@ExtendWith(MockitoExtension.class)
class LimitAspectTest {

    @Mock
    private RedisTemplate<Object, Object> redisTemplate;

    private LimitAspect limitAspect;

    @BeforeEach
    void setUp() {
        limitAspect = new LimitAspect(redisTemplate);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @SuppressWarnings("unchecked")
    void ipLimitBindsDirectRemoteAddrEvenWithCustomKeyAndIgnoresSpoofedHeaders() throws Throwable {
        MockHttpServletRequest reqA = new MockHttpServletRequest("POST", "/auth/login");
        reqA.setRemoteAddr("192.168.1.10");
        reqA.addHeader("X-Forwarded-For", "1.1.1.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(reqA));

        ProceedingJoinPoint joinPoint = mockJoinPoint("ipLimitedEndpoint");
        when(joinPoint.proceed()).thenReturn("ok");
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any())).thenReturn(1L);

        assertEquals("ok", limitAspect.around(joinPoint));

        ArgumentCaptor<List<Object>> keyCaptor = ArgumentCaptor.forClass(List.class);
        verify(redisTemplate).execute(any(RedisScript.class), keyCaptor.capture(), eq(5), eq(60));
        String keyA = String.valueOf(keyCaptor.getValue().get(0));
        assertTrue(keyA.contains("auth_login_192.168.1.10"));
        assertFalse(keyA.contains("1.1.1.1"));

        MockHttpServletRequest reqB = new MockHttpServletRequest("POST", "/auth/login");
        reqB.setRemoteAddr("192.168.1.20");
        reqB.addHeader("X-Forwarded-For", "1.1.1.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(reqB));

        assertEquals("ok", limitAspect.around(joinPoint));
        verify(redisTemplate, times(2)).execute(any(RedisScript.class), keyCaptor.capture(), eq(5), eq(60));
        String keyB = String.valueOf(keyCaptor.getValue().get(0));
        assertTrue(keyB.contains("auth_login_192.168.1.20"));
        assertNotEquals(keyA, keyB);
    }

    @Test
    @SuppressWarnings("unchecked")
    void exceedingLimitThrowsHttp429TooManyRequests() throws Throwable {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/auth/code");
        req.setRemoteAddr("10.0.0.9");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));

        ProceedingJoinPoint joinPoint = mockJoinPoint("ipLimitedEndpoint");
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any())).thenReturn(6L);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> limitAspect.around(joinPoint));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), ex.getStatus());
        verify(joinPoint, never()).proceed();
    }

    @Test
    @SuppressWarnings("unchecked")
    void customerLimitUsesGlobalCustomKeyWithoutIp() throws Throwable {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/export");
        req.setRemoteAddr("10.0.0.9");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));

        ProceedingJoinPoint joinPoint = mockJoinPoint("customerLimitedEndpoint");
        when(joinPoint.proceed()).thenReturn("ok");
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any())).thenReturn(1L);

        assertEquals("ok", limitAspect.around(joinPoint));

        ArgumentCaptor<List<Object>> keyCaptor = ArgumentCaptor.forClass(List.class);
        verify(redisTemplate).execute(any(RedisScript.class), keyCaptor.capture(), eq(3), eq(10));
        String key = String.valueOf(keyCaptor.getValue().get(0));
        assertTrue(key.contains("export_report"));
        assertFalse(key.contains("10.0.0.9"));
    }

    private ProceedingJoinPoint mockJoinPoint(String methodName) throws NoSuchMethodException {
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        MethodSignature signature = mock(MethodSignature.class);
        Method method = SampleTarget.class.getDeclaredMethod(methodName);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(method);
        return joinPoint;
    }

    static class SampleTarget {

        @Limit(key = "auth_login", period = 60, count = 5, name = "登录", prefix = "limit", limitType = LimitType.IP)
        void ipLimitedEndpoint() {
        }

        @Limit(key = "export_report", period = 10, count = 3, name = "导出", prefix = "limit", limitType = LimitType.CUSTOMER)
        void customerLimitedEndpoint() {
        }
    }
}
