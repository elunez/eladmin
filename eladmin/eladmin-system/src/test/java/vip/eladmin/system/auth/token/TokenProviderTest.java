package vip.eladmin.system.auth.token;

import org.junit.jupiter.api.Test;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.auth.config.SecurityProperties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class TokenProviderTest {

    @Test
    void sessionKeysUseConfiguredPrefixForLookupAndUserScans() {
        SecurityProperties properties = new SecurityProperties();
        properties.setOnlineKey("custom:");
        TokenProvider provider = new TokenProvider(properties, mock(RedisUtils.class));
        String prefix = provider.sessionKeyPrefix();
        assertEquals("online_session:custom:", prefix);

        String userPrefix = provider.sessionKeyPrefix("test");
        assertTrue(userPrefix.startsWith(prefix));
        String sessionId = userPrefix.substring(prefix.length()) + "0123456789abcdef0123456789abcdef";
        assertEquals(prefix + sessionId, provider.sessionKey(sessionId));
    }
}
