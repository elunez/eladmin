package vip.eladmin.common.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;
import vip.eladmin.common.config.RedisConfiguration;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link RedisUtils} 反序列化降级、集合归一化与 Jackson 3 序列化往返单元测试
 */
@ExtendWith(MockitoExtension.class)
class RedisUtilsTest {

    @Mock
    private RedisTemplate<Object, Object> redisTemplate;

    @Mock
    private ValueOperations<Object, Object> valueOperations;

    @Test
    void readMethodsTreatSerializationFailureAsMissWithoutDeletingKey() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("legacy:key")).thenThrow(new SerializationException("legacy fastjson2 payload"));

        RedisUtils redisUtils = new RedisUtils(redisTemplate);

        assertNull(redisUtils.get("legacy:key"));
        assertNull(redisUtils.get("legacy:key", String.class));
        assertNull(redisUtils.getList("legacy:key", String.class));
        assertNull(redisUtils.getStr("legacy:key"));

        verify(redisTemplate, never()).delete("legacy:key");
    }

    @Test
    void getConvertsIntegerToLongAndFormattedDateTimeString() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("role::auth:rev:1")).thenReturn(42);
        when(valueOperations.get("time:key")).thenReturn("2026-12-21 09:30:00");

        RedisUtils redisUtils = new RedisUtils(redisTemplate);

        assertEquals(42L, redisUtils.get("role::auth:rev:1", Long.class));
        assertEquals(LocalDateTime.of(2026, 12, 21, 9, 30, 0), redisUtils.get("time:key", LocalDateTime.class));
    }

    @Test
    void setNormalizesImmutableCollectionsForJackson3RoundTrip() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        RedisUtils redisUtils = new RedisUtils(redisTemplate);
        RedisSerializer<Object> serializer = RedisConfiguration.createJsonRedisSerializer();

        assertTrue(redisUtils.set("immutable:list", List.of("a", "b"), 60, TimeUnit.SECONDS));
        ArgumentCaptor<Object> listCaptor = ArgumentCaptor.forClass(Object.class);
        verify(valueOperations).set(eq("immutable:list"), listCaptor.capture(), eq(60L), eq(TimeUnit.SECONDS));
        assertInstanceOf(ArrayList.class, listCaptor.getValue());
        assertEquals(List.of("a", "b"), serializer.deserialize(serializer.serialize(listCaptor.getValue())));

        assertTrue(redisUtils.set("immutable:set", Set.of("x")));
        ArgumentCaptor<Object> setCaptor = ArgumentCaptor.forClass(Object.class);
        verify(valueOperations).set(eq("immutable:set"), setCaptor.capture());
        assertInstanceOf(LinkedHashSet.class, setCaptor.getValue());
        assertEquals(Set.of("x"), serializer.deserialize(serializer.serialize(setCaptor.getValue())));

        assertTrue(redisUtils.set("immutable:map", Map.of("k", "v"), 30));
        ArgumentCaptor<Object> mapCaptor = ArgumentCaptor.forClass(Object.class);
        verify(valueOperations).set(eq("immutable:map"), mapCaptor.capture(), eq(30L), eq(TimeUnit.SECONDS));
        assertInstanceOf(LinkedHashMap.class, mapCaptor.getValue());
        assertEquals(Map.of("k", "v"), serializer.deserialize(serializer.serialize(mapCaptor.getValue())));
    }

    @Test
    void serializerHandlesPrimitivesDatesAndCollections() {
        RedisSerializer<Object> serializer = RedisConfiguration.createJsonRedisSerializer();

        assertEquals(5, serializer.deserialize("5".getBytes(StandardCharsets.UTF_8)));
        assertEquals("hello", serializer.deserialize(serializer.serialize("hello")));
        assertEquals(Boolean.TRUE, serializer.deserialize(serializer.serialize(Boolean.TRUE)));
        assertEquals(42, serializer.deserialize(serializer.serialize(42L)));

        Timestamp ts = Timestamp.valueOf("2026-12-21 09:30:00");
        assertEquals(ts, serializer.deserialize(serializer.serialize(ts)));

        Date date = new Date(ts.getTime());
        assertEquals(date, serializer.deserialize(serializer.serialize(date)));

        LocalDateTime ldt = LocalDateTime.of(2026, 12, 21, 9, 30, 0);
        Object deserializedLdt = serializer.deserialize(serializer.serialize(ldt));
        assertEquals("2026-12-21 09:30:00", deserializedLdt);
        assertEquals(ldt, JsonUtils.convertValue(deserializedLdt, LocalDateTime.class));

        assertEquals(Collections.emptyList(), serializer.deserialize(serializer.serialize(Collections.emptyList())));
        assertEquals(Collections.singletonList("ok"), serializer.deserialize(serializer.serialize(Collections.singletonList("ok"))));
    }
}
