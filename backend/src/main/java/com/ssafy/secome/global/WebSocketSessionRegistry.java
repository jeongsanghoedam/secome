package com.ssafy.secome.global;

import java.security.Principal;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.handler.WebSocketHandlerDecoratorFactory;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * memberId ↔ WebSocket 세션 추적. 강퇴·탈퇴 시 살아 있는 구독을 강제로 끊기 위해 있다 —
 * chat_room_member 행을 지워도 브로커에 이미 등록된 구독은 남아서, 쓰기는 SEND 재검증이
 * 막지만 읽기(도청)는 안 막힌다.
 *
 * <p>세션 객체(sessionId→세션)는 핸들러 데코레이터가, 소유자(memberId→sessionId)는 CONNECT
 * 이벤트가 등록한다. 닫히면 두 매핑을 모두 지운다 — 안 지우면 메모리 누수.
 */
@Component
public class WebSocketSessionRegistry {

    private final Map<String, WebSocketSession> sessionsById = new ConcurrentHashMap<>();
    private final Map<Long, Set<String>> sessionIdsByMemberId = new ConcurrentHashMap<>();

    /** {@code WebSocketConfig} 가 전송 계층에 끼운다. 세션 객체를 잡을 수 있는 곳이 여기뿐이다. */
    public WebSocketHandlerDecoratorFactory decoratorFactory() {
        return handler -> new WebSocketHandlerDecorator(handler) {
            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                sessionsById.put(session.getId(), session);
                super.afterConnectionEstablished(session);
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) throws Exception {
                sessionsById.remove(session.getId());
                super.afterConnectionClosed(session, closeStatus);
            }
        };
    }

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        Long memberId = memberIdOf(event.getUser());
        String sessionId = StompHeaderAccessor.wrap(event.getMessage()).getSessionId();
        if (memberId == null || sessionId == null) {
            return;
        }
        // 생성과 추가가 한 원자 구간이어야 한다. computeIfAbsent 가 돌려준 집합에 밖에서 add 하면,
        // 그 사이 마지막 세션이 빠지며 엔트리째 지워진 집합(onDisconnected)에 넣게 된다 — 소켓은
        // 열려 있는데 매핑이 통째로 사라져 영구 오프라인이 되고 closeAll 도 그 세션을 못 찾는다.
        sessionIdsByMemberId.compute(memberId, (ignored, sessionIds) -> {
            Set<String> ids = (sessionIds != null) ? sessionIds : ConcurrentHashMap.newKeySet();
            ids.add(sessionId);
            return ids;
        });
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        sessionsById.remove(event.getSessionId());
        Long memberId = memberIdOf(event.getUser());
        if (memberId == null) {
            return;
        }
        sessionIdsByMemberId.computeIfPresent(memberId, (ignored, sessionIds) -> {
            sessionIds.remove(event.getSessionId());
            return sessionIds.isEmpty() ? null : sessionIds;
        });
    }

    /** 후보 중 살아 있는 WS 세션을 가진 회원만. 프로젝트 멤버 목록이 온라인 표시에 쓴다. */
    public Set<Long> onlineMemberIds(Collection<Long> candidateMemberIds) {
        return candidateMemberIds.stream()
                .filter(this::hasOpenSession)
                .collect(Collectors.toSet());
    }

    /**
     * 매핑 존재만으로 판정하지 않는다 — connected 이벤트(clientOutbound 스레드)와 disconnect
     * 이벤트(WebSocket 컨테이너 스레드)는 순서 보장이 없어, CONNECT 직후 끊긴 세션은 매핑이
     * 나중에 추가돼 아무도 지우지 않는 stale id 로 남는다. 그러면 그 회원이 서버 재시작까지
     * 온라인으로 보인다. 데코레이터가 {@code sessionsById} 를 먼저 지우므로 여기서 걸러진다.
     */
    private boolean hasOpenSession(Long memberId) {
        return sessionIdsByMemberId.getOrDefault(memberId, Set.of()).stream()
                .map(sessionsById::get)
                .anyMatch(session -> session != null && session.isOpen());
    }

    /**
     * 그 회원의 세션을 전부 닫는다. 닫힘이 disconnect 이벤트를 다시 태워 매핑도 정리된다.
     *
     * <p>실패를 세션 단위로 격리한다. 호출부는 전부 커밋 후({@code afterCommit}) 부르는데, 거기서
     * 던진 예외는 Spring 이 삼키지 않고 그대로 올라간다 — 로그아웃이면 refresh 는 이미 지워진 채
     * 500 이 나가 만료 쿠키를 못 내리고, 강퇴면 멤버 행만 지워진 채 응답이 깨진다. 게다가 루프가
     * 끊겨 나머지 세션은 살아남는다. 세션 종료는 best-effort 라 여기서 막는 게 맞다.
     */
    public void closeAll(Long memberId) {
        for (String sessionId : sessionIdsByMemberId.getOrDefault(memberId, Set.of())) {
            WebSocketSession session = sessionsById.get(sessionId);
            if (session == null) {
                continue;
            }
            try {
                session.close(CloseStatus.NORMAL);
            } catch (Exception ignored) {
                // 이미 끊겼거나 닫는 중 — 정리는 disconnect 이벤트가 한다. 한 세션의 실패가
                // 나머지 세션 종료를 막지 않는다.
            }
        }
    }

    // CONNECT 인증(StompAuthInterceptor)이 memberId 를 이름으로 담아 둔다
    private Long memberIdOf(Principal user) {
        return (user != null) ? Long.valueOf(user.getName()) : null;
    }
}
