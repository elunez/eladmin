package vip.eladmin.common.websocket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import jakarta.websocket.CloseReason;
import jakarta.websocket.Session;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * {@link WebSocketServer} 会话关闭并发安全单元测试
 */
@ExtendWith(MockitoExtension.class)
class WebSocketServerTest {

    @Mock
    private Session matchingOpenSession;

    @Mock
    private Session matchingClosedSession;

    @Mock
    private Session otherSession;

    @Test
    @SuppressWarnings("unchecked")
    void closeSessionClosesOnlyMatchingOpenSessionsSafely() throws Exception {
        Set<WebSocketServer> socketSet = (Set<WebSocketServer>) ReflectionTestUtils.getField(WebSocketServer.class, "webSocketSet");
        WebSocketServer s1 = createSocket(matchingOpenSession, "sid-1", "session-a");
        WebSocketServer s2 = createSocket(matchingClosedSession, "sid-2", "session-a");
        WebSocketServer s3 = createSocket(otherSession, "sid-3", "session-b");

        when(matchingOpenSession.isOpen()).thenReturn(true);
        when(matchingClosedSession.isOpen()).thenReturn(false);

        socketSet.add(s1);
        socketSet.add(s2);
        socketSet.add(s3);
        try {
            WebSocketServer.closeSession("session-a");

            verify(matchingOpenSession).close(any(CloseReason.class));
            verify(matchingClosedSession, never()).close(any(CloseReason.class));
            verify(otherSession, never()).close(any(CloseReason.class));
            assertFalse(socketSet.contains(s1));
            assertFalse(socketSet.contains(s2));
            assertTrue(socketSet.contains(s3));
        } finally {
            socketSet.remove(s1);
            socketSet.remove(s2);
            socketSet.remove(s3);
        }
    }

    private WebSocketServer createSocket(Session session, String sid, String sessionId) {
        WebSocketServer server = new WebSocketServer();
        ReflectionTestUtils.setField(server, "session", session);
        ReflectionTestUtils.setField(server, "sid", sid);
        ReflectionTestUtils.setField(server, "sessionId", sessionId);
        return server;
    }
}
