package vip.eladmin.system.auth.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vip.eladmin.common.config.RedisConfiguration;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.system.model.resp.*;

import java.sql.Timestamp;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link UserCacheManager} 与 Jackson 3 Redis 序列化往返及事务同步单元测试
 */
@ExtendWith(MockitoExtension.class)
class UserCacheManagerTest {

    @Mock
    private RedisUtils redisUtils;

    @Test
    void jackson3RedisRoundTripPreservesJwtUserDtoAndOnlineSession() {
        RedisSerializer<Object> serializer = RedisConfiguration.createJsonRedisSerializer();
        Timestamp now = Timestamp.valueOf("2026-12-21 09:30:00");
        Date loginDate = new Date(now.getTime());

        DeptSmallDto dept = new DeptSmallDto();
        dept.setId(2L);
        dept.setName("研发部");

        RoleSmallDto role = new RoleSmallDto();
        role.setId(1L);
        role.setName("超级管理员");
        role.setCode("super_admin");

        UserDto user = new UserDto();
        user.setId(7L);
        user.setUsername("alice");
        user.setPassword("$2a$10$encoded");
        user.setEnabled(true);
        user.setDept(dept);
        user.setRoles(new LinkedHashSet<>(Collections.singleton(role)));
        user.setCreateTime(now);
        user.setPwdResetTime(loginDate);

        JwtUserDto original = new JwtUserDto(user, new ArrayList<>(Collections.singletonList(new AuthorityDto("user:list"))));
        original.setAuthorizationRevision(3L);

        byte[] serialized = serializer.serialize(original);
        Object parsedObj = serializer.deserialize(serialized);
        assertInstanceOf(JwtUserDto.class, parsedObj);

        JwtUserDto parsed = (JwtUserDto) parsedObj;
        assertNotNull(parsed.getUser());
        assertEquals("alice", parsed.getUsername());
        assertEquals("$2a$10$encoded", parsed.getPassword());
        assertEquals(now, parsed.getUser().getCreateTime());
        assertEquals(loginDate, parsed.getUser().getPwdResetTime());
        assertEquals("研发部", parsed.getUser().getDept().getName());
        assertEquals(Collections.singleton("user:list"), parsed.getPermissions());
        assertEquals(3L, parsed.getAuthorizationRevision());

        OnlineUserDto onlineUser = new OnlineUserDto("sid-1", "alice", "爱丽丝", "研发部", "Chrome", "127.0.0.1", "内网IP", loginDate);
        OnlineSession session = new OnlineSession(onlineUser, "token-hash");
        OnlineSession parsedSession = (OnlineSession) serializer.deserialize(serializer.serialize(session));
        assertNotNull(parsedSession);
        assertEquals("token-hash", parsedSession.getTokenHash());
        assertEquals(loginDate, parsedSession.getUser().getLoginTime());
    }

    @Test
    void getUserCacheChecksAuthorizationRevisionAndReadsLongRevision() {
        UserCacheManager manager = new UserCacheManager();
        ReflectionTestUtils.setField(manager, "redisUtils", redisUtils);

        UserDto user = new UserDto();
        user.setId(5L);
        user.setUsername("bob");
        user.setPassword("encoded-password");
        JwtUserDto cached = new JwtUserDto(user, Collections.emptyList());
        cached.setAuthorizationRevision(2L);

        when(redisUtils.get(LoginProperties.cacheKey + "bob", JwtUserDto.class)).thenReturn(cached);
        when(redisUtils.get(CacheKey.ROLE_AUTH_REVISION + 5L, Long.class)).thenReturn(2L, 3L);

        assertSame(cached, manager.getUserCache("Bob"));
        assertNull(manager.getUserCache("Bob"));

        when(redisUtils.get(CacheKey.ROLE_AUTH_REVISION + 6L, Long.class)).thenReturn(null);
        assertEquals(0L, manager.authorizationRevision(6L));
    }

    @Test
    void addUserCacheUsesCanonicalUsernameAndNormalizesWhitespace() {
        UserCacheManager manager = new UserCacheManager();
        ReflectionTestUtils.setField(manager, "redisUtils", redisUtils);
        ReflectionTestUtils.setField(manager, "idleTime", 3600L);

        UserDto user = new UserDto();
        user.setId(1L);
        user.setUsername(" Admin ");
        user.setPassword("encoded-password");
        JwtUserDto dto = new JwtUserDto(user, Collections.emptyList());

        manager.addUserCache(dto);

        verify(redisUtils).set(eq(LoginProperties.cacheKey + "admin"), eq(dto), anyLong());
        verify(redisUtils, never()).set(eq(LoginProperties.cacheKey + "\u00e1dm\u00edn"), eq(dto), anyLong());

        manager.cleanUserCache(" Admin ");
        verify(redisUtils).del(LoginProperties.cacheKey + "admin");
    }

    @Test
    void getUserCacheRejectsStaleAliasEntryWithMismatchedCanonicalUsername() {
        UserCacheManager manager = new UserCacheManager();
        ReflectionTestUtils.setField(manager, "redisUtils", redisUtils);

        UserDto user = new UserDto();
        user.setId(1L);
        user.setUsername("admin");
        user.setPassword("encoded-password");
        JwtUserDto staleAliasEntry = new JwtUserDto(user, Collections.emptyList());
        staleAliasEntry.setAuthorizationRevision(0L);

        when(redisUtils.get(LoginProperties.cacheKey + "\u00e1dm\u00edn", JwtUserDto.class)).thenReturn(staleAliasEntry);

        assertNull(manager.getUserCache("\u00e1dm\u00edn"));
        verify(redisUtils, never()).get(eq(CacheKey.ROLE_AUTH_REVISION + 1L), eq(Long.class));
    }

    @Test
    void runAfterCommitExecutesOnlyOnCommitOrWithoutTransaction() {
        AtomicInteger counter = new AtomicInteger();
        UserCacheManager.runAfterCommit(counter::incrementAndGet);
        assertEquals(1, counter.get());

        TransactionSynchronizationManager.initSynchronization();
        try {
            UserCacheManager.runAfterCommit(counter::incrementAndGet);
            assertEquals(1, counter.get());
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            }
            assertEquals(1, counter.get());
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }
            assertEquals(2, counter.get());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
