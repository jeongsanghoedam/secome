package com.ssafy.secome.auth.presentation;

import com.ssafy.secome.auth.infrastructure.JwtProvider;
import io.jsonwebtoken.JwtException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * {@link JwtAuthenticationFilter} 의 STOMP 판. WebSocket 은 핸드셰이크 한 번만 HTTP 라
 * 서블릿 필터를 타지 않으므로, CONNECT 프레임에서 JWT 를 다시 검증한다.
 *
 * <p>여기서 붙인 사용자는 연결이 살아 있는 동안 모든 프레임에 따라다닌다. 인가(어느 방을
 * 구독·전송할 수 있는가)는 chat 도메인의 몫이라 여기서 하지 않는다.
 */
@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

    private final JwtProvider jwtProvider;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        // wrap(message) 는 헤더 "복사본" 위의 accessor 라 거기에 setUser 해도 원본에 반영되지
        // 않는다 — 인증이 조용히 증발한다. 메시지에 붙어 있는 accessor 를 꺼내 쓴다.
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || !isConnect(accessor.getCommand())) {
            return message;
        }
        Long memberId = jwtProvider.getMemberIdFromAccessToken(resolveToken(accessor));
        // HTTP 쪽과 같은 형태로 담는다. principal.getName() 이 memberId 문자열이다.
        accessor.setUser(new UsernamePasswordAuthenticationToken(memberId, null, List.of()));
        return message;
    }

    private boolean isConnect(StompCommand command) {
        return StompCommand.CONNECT.equals(command) || StompCommand.STOMP.equals(command);
    }

    private String resolveToken(StompHeaderAccessor accessor) {
        String bearer = accessor.getFirstNativeHeader("Authorization");
        if (!StringUtils.hasText(bearer) || !bearer.startsWith("Bearer ")) {
            // 만료·위조와 마찬가지로 연결을 거부한다. 토큰 없는 연결을 통과시키면 이후
            // 모든 프레임이 "사용자 없음"으로 흘러 들어간다.
            throw new JwtException("STOMP CONNECT 에 인증 토큰이 없습니다.");
        }
        return bearer.substring(7);
    }
}
