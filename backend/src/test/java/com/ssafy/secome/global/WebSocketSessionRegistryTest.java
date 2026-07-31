package com.ssafy.secome.global;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
    @DisplayName("한 세션을 못 닫아도 예외가 새지 않고 나머지 세션은 닫는다")
    void 종료_실패_격리() throws Exception {
        WebSocketSession second = 연결(10L, "s2");
        // 호출부는 afterCommit 이라 여기서 새면 커밋된 트랜잭션 뒤에 500 이 나간다
        willThrow(new IllegalStateException("이미 닫히는 중")).given(session).close(CloseStatus.NORMAL);
        willThrow(new IllegalStateException("이미 닫히는 중")).given(second).close(CloseStatus.NORMAL);

        registry.closeAll(10L);

        verify(session).close(CloseStatus.NORMAL);
        verify(second).close(CloseStatus.NORMAL); // 첫 실패가 루프를 끊지 않았다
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

    /**
     * 네트워크가 끊겨 재연결할 때 실제로 열리는 구간이다 — 옛 세션의 disconnect(WS 컨테이너 스레드)와
     * 새 세션의 connected(clientOutbound 스레드)가 겹친다. 그 회원의 마지막 세션이 빠지면서 엔트리째
     * 지워지는 사이에 새 sessionId 를 넣으면, 소켓은 열려 있는데 매핑이 통째로 사라진다.
     */
    @Test
    @DisplayName("마지막 세션 disconnect 와 새 connect 가 겹쳐도 새 세션 매핑이 유실되지 않는다")
    void 재연결_경쟁() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int i = 0; i < 2_000; i++) {
                WebSocketSessionRegistry racing = new WebSocketSessionRegistry();
                WebSocketHandler handler = racing.decoratorFactory().decorate(mock(WebSocketHandler.class));
                handler.afterConnectionEstablished(열린_세션("s1"));
                racing.onConnected(new SessionConnectedEvent(this, connectedMessage("s1"), principal(10L)));
                handler.afterConnectionEstablished(열린_세션("s2"));

                CyclicBarrier start = new CyclicBarrier(2);
                Future<?> 끊김 = pool.submit(() -> {
                    출발(start);
                    racing.onDisconnected(disconnectEvent(10L, "s1"));
                });
                Future<?> 재연결 = pool.submit(() -> {
                    출발(start);
                    racing.onConnected(new SessionConnectedEvent(this, connectedMessage("s2"), principal(10L)));
                });
                끊김.get();
                재연결.get();

                assertThat(racing.onlineMemberIds(List.of(10L)))
                        .as("반복 %d — 열려 있는 s2 의 매핑이 사라졌다", i)
                        .containsExactly(10L);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private WebSocketSession 열린_세션(String sessionId) {
        WebSocketSession newSession = mock(WebSocketSession.class);
        given(newSession.getId()).willReturn(sessionId);
        given(newSession.isOpen()).willReturn(true);
        return newSession;
    }

    private void 출발(CyclicBarrier barrier) {
        try {
            barrier.await();
        } catch (InterruptedException | BrokenBarrierException e) {
            throw new IllegalStateException(e);
        }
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
