package com.ssafy.secome.global;

import java.io.IOException;
import java.security.Principal;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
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
        sessionIdsByMemberId.computeIfAbsent(memberId, ignored -> ConcurrentHashMap.newKeySet()).add(sessionId);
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

    /** 그 회원의 세션을 전부 닫는다. 닫힘이 disconnect 이벤트를 다시 태워 매핑도 정리된다. */
    public void closeAll(Long memberId) {
        for (String sessionId : sessionIdsByMemberId.getOrDefault(memberId, Set.of())) {
            WebSocketSession session = sessionsById.get(sessionId);
            if (session == null) {
                continue;
            }
            try {
                session.close(CloseStatus.NORMAL);
            } catch (IOException ignored) {
                // 이미 끊긴 세션 — 정리는 disconnect 이벤트가 한다
            }
        }
    }

    // CONNECT 인증(StompAuthInterceptor)이 memberId 를 이름으로 담아 둔다
    private Long memberIdOf(Principal user) {
        return (user != null) ? Long.valueOf(user.getName()) : null;
    }
}
