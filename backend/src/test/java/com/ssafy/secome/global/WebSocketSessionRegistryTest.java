package com.ssafy.secome.global;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * §5-9 의 핵심은 "강퇴하면 그 회원의 살아 있는 세션이 실제로 닫히는가"다. 세션 등록은
 * 데코레이터와 CONNECT 이벤트 두 경로로 갈라져 있어, 둘을 실제 흐름 순서대로 태워 검증한다.
 */
class WebSocketSessionRegistryTest {

    private final WebSocketSessionRegistry registry = new WebSocketSessionRegistry();
    private final WebSocketHandler decorated = registry.decoratorFactory().decorate(mock(WebSocketHandler.class));

    private WebSocketSession session;

    @BeforeEach
    void 세션_연결() throws Exception {
        session = 연결(10L, "s1");
    }

    @Test
    @DisplayName("closeAll 은 그 회원의 세션을 닫는다")
    void 회원_세션_닫기() throws Exception {
        registry.closeAll(10L);

        verify(session).close(CloseStatus.NORMAL);
    }

    @Test
    @DisplayName("다른 회원의 세션은 닫지 않는다")
    void 다른_회원_무관() throws Exception {
        WebSocketSession other = 연결(20L, "s2");

        registry.closeAll(10L);

        verify(other, never()).close(CloseStatus.NORMAL);
    }

    @Test
    @DisplayName("이미 끊긴 세션은 닫지 않는다 — 매핑이 남아 있으면 메모리 누수다")
    void 끊긴_세션_정리() throws Exception {
        decorated.afterConnectionClosed(session, CloseStatus.NORMAL);
        registry.onDisconnected(new SessionDisconnectEvent(
                this, MessageBuilder.withPayload(new byte[0]).build(), "s1", CloseStatus.NORMAL, principal(10L)));

        registry.closeAll(10L);

        verify(session, never()).close(CloseStatus.NORMAL);
    }

    private WebSocketSession 연결(Long memberId, String sessionId) throws Exception {
        WebSocketSession newSession = mock(WebSocketSession.class);
        given(newSession.getId()).willReturn(sessionId);
        decorated.afterConnectionEstablished(newSession);
        registry.onConnected(new SessionConnectedEvent(this, connectedMessage(sessionId), principal(memberId)));
        return newSession;
    }

    private Message<byte[]> connectedMessage(String sessionId) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECTED);
        accessor.setSessionId(sessionId);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private UsernamePasswordAuthenticationToken principal(Long memberId) {
        return new UsernamePasswordAuthenticationToken(memberId, null, List.of());
    }
}
