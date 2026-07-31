package com.ssafy.secome.global;

import static org.assertj.core.api.Assertions.assertThat;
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
        연결_해제(session, 10L, "s1");

        registry.closeAll(10L);

        verify(session, never()).close(CloseStatus.NORMAL);
    }

    @Test
    @DisplayName("연결된 회원만 온라인으로 반환한다")
    void 온라인_회원_조회() {
        assertThat(registry.onlineMemberIds(List.of(10L, 20L))).containsExactly(10L);
    }

    @Test
    @DisplayName("연결이 끊긴 회원은 온라인이 아니다")
    void 끊긴_회원_오프라인() throws Exception {
        연결_해제(session, 10L, "s1");

        assertThat(registry.onlineMemberIds(List.of(10L))).isEmpty();
    }

    @Test
    @DisplayName("후보에 없는 회원은 온라인이어도 반환하지 않는다")
    void 후보_밖_제외() {
        assertThat(registry.onlineMemberIds(List.of(20L))).isEmpty();
    }

    @Test
    @DisplayName("후보가 비면 빈 결과다")
    void 빈_후보() {
        assertThat(registry.onlineMemberIds(List.of())).isEmpty();
    }

    @Test
    @DisplayName("세션이 닫혀 있으면 매핑이 남아 있어도 오프라인이다")
    void 닫힌_세션_오프라인() {
        given(session.isOpen()).willReturn(false);

        assertThat(registry.onlineMemberIds(List.of(10L))).isEmpty();
    }

    @Test
    @DisplayName("disconnect 가 connected 보다 먼저 와도 유령이 남지 않는다 — 두 이벤트는 다른 스레드다")
    void 이벤트_역전_유령() throws Exception {
        WebSocketSession ghost = mock(WebSocketSession.class);
        given(ghost.getId()).willReturn("s2");
        decorated.afterConnectionEstablished(ghost);
        decorated.afterConnectionClosed(ghost, CloseStatus.NORMAL);
        registry.onDisconnected(disconnectEvent(20L, "s2"));

        // 뒤늦게 도착한 connected 가 아무도 지우지 않을 sessionId 를 매핑에 넣는다
        registry.onConnected(new SessionConnectedEvent(this, connectedMessage("s2"), principal(20L)));

        assertThat(registry.onlineMemberIds(List.of(20L))).isEmpty();
    }

    @Test
    @DisplayName("멀티탭에서 세션 하나만 끊기면 여전히 온라인, 둘 다 끊기면 오프라인")
    void 다중_세션() throws Exception {
        WebSocketSession second = 연결(10L, "s2");

        연결_해제(second, 10L, "s2");
        assertThat(registry.onlineMemberIds(List.of(10L))).containsExactly(10L);

        연결_해제(session, 10L, "s1");
        assertThat(registry.onlineMemberIds(List.of(10L))).isEmpty();
    }

    private WebSocketSession 연결(Long memberId, String sessionId) throws Exception {
        WebSocketSession newSession = mock(WebSocketSession.class);
        given(newSession.getId()).willReturn(sessionId);
        given(newSession.isOpen()).willReturn(true);
        decorated.afterConnectionEstablished(newSession);
        registry.onConnected(new SessionConnectedEvent(this, connectedMessage(sessionId), principal(memberId)));
        return newSession;
    }

    private void 연결_해제(WebSocketSession target, Long memberId, String sessionId) throws Exception {
        decorated.afterConnectionClosed(target, CloseStatus.NORMAL);
        registry.onDisconnected(disconnectEvent(memberId, sessionId));
    }

    private SessionDisconnectEvent disconnectEvent(Long memberId, String sessionId) {
        return new SessionDisconnectEvent(
                this, MessageBuilder.withPayload(new byte[0]).build(), sessionId, CloseStatus.NORMAL, principal(memberId));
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
