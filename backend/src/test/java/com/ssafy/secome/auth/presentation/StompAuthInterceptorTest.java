package com.ssafy.secome.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.secome.auth.infrastructure.JwtProvider;
import io.jsonwebtoken.JwtException;
import java.security.Principal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;

class StompAuthInterceptorTest {

    private static final JwtProvider JWT_PROVIDER =
            new JwtProvider("test-secret-key-must-be-at-least-32-bytes-long!!", 60_000L, 120_000L);
    private static final JwtProvider EXPIRED_JWT_PROVIDER =
            new JwtProvider("test-secret-key-must-be-at-least-32-bytes-long!!", -1L, 120_000L);

    private final StompAuthInterceptor interceptor = new StompAuthInterceptor(JWT_PROVIDER);

    @Test
    @DisplayName("유효한 토큰이면 사용자가 붙는다 — 원본 메시지에 반영돼야 한다")
    void 인증_성공() {
        Message<byte[]> message = connectWith("Bearer " + JWT_PROVIDER.createAccessToken(10L));

        Message<?> result = interceptor.preSend(message, null);

        // wrap 복사본에 setUser 하면 여기서 null 이 된다 — 인증이 조용히 증발하는 함정
        assertThat(memberIdOf(result)).isEqualTo("10");
    }

    @Test
    @DisplayName("토큰이 없으면 연결을 거부한다")
    void 토큰_없음() {
        assertThatThrownBy(() -> interceptor.preSend(connectWith(null), null))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Bearer 형식이 아니면 연결을 거부한다")
    void 형식_오류() {
        assertThatThrownBy(() -> interceptor.preSend(connectWith("some-token"), null))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("만료된 토큰이면 연결을 거부한다")
    void 만료_토큰() {
        String expired = EXPIRED_JWT_PROVIDER.createAccessToken(10L);

        assertThatThrownBy(() -> interceptor.preSend(connectWith("Bearer " + expired), null))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("다른 키로 서명한 토큰이면 연결을 거부한다")
    void 위조_토큰() {
        JwtProvider attacker =
                new JwtProvider("attacker-secret-key-must-be-at-least-32-bytes!!", 60_000L, 120_000L);
        String forged = attacker.createAccessToken(10L);

        assertThatThrownBy(() -> interceptor.preSend(connectWith("Bearer " + forged), null))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("refresh 토큰으로는 연결할 수 없다")
    void 리프레시_토큰() {
        String refresh = JWT_PROVIDER.createRefreshToken(10L);

        assertThatThrownBy(() -> interceptor.preSend(connectWith("Bearer " + refresh), null))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("CONNECT 가 아닌 프레임은 그대로 흘려보낸다 — 인증은 연결에 한 번뿐")
    void 다른_프레임은_통과() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, null);

        assertThat(result).isSameAs(message);
    }

    private Message<byte[]> connectWith(String authorization) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLeaveMutable(true);
        if (authorization != null) {
            accessor.setNativeHeader("Authorization", authorization);
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private String memberIdOf(Message<?> message) {
        Principal user = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class).getUser();
        return user == null ? null : user.getName();
    }
}
