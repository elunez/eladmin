package vip.eladmin.system.auth.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONWriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.auth.config.LoginProperties;
import vip.eladmin.system.model.resp.AuthorityDto;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.model.resp.UserDto;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link UserCacheManager} 与 FastJson2 序列化往返及事务同步单元测试
 */
@ExtendWith(MockitoExtension.class)
class UserCacheManagerTest {

    @Mock
    private RedisUtils redisUtils;

    @Test
    void fastJson2RoundTripPreservesJwtUserDtoAuthorizationRevision() {
        JSONFactory.getDefaultObjectReaderProvider().addAutoTypeAccept("vip.eladmin");
        UserDto user = new UserDto();
        user.setId(7L);
        user.setUsername("alice");
        user.setPassword("encoded-password");
        user.setEnabled(true);

        JwtUserDto original = new JwtUserDto(user, Collections.singletonList(new AuthorityDto("user:list")));
        original.setAuthorizationRevision(3L);

        String json = JSON.toJSONString(original, JSONWriter.Feature.WriteClassName);
        Object parsedObj = JSON.parseObject(json, Object.class);
        assertTrue(parsedObj instanceof JwtUserDto);

        JwtUserDto parsed = (JwtUserDto) parsedObj;
        assertNotNull(parsed.getUser());
        assertEquals("alice", parsed.getUsername());
        assertEquals("encoded-password", parsed.getPassword());
        assertEquals(Collections.singleton("user:list"), parsed.getPermissions());
        assertEquals(3L, parsed.getAuthorizationRevision());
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
