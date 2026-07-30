package com.ssafy.secome.chat.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.chat.application.ChatRoomQueryService;
import com.ssafy.secome.chat.application.NotChatRoomMemberException;
import java.security.Principal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class ChatDestinationInterceptorTest {

    private static final Principal MEMBER = new UsernamePasswordAuthenticationToken(10L, null, List.of());

    @Mock
    private ChatRoomQueryService chatRoomQueryService;

    @InjectMocks
    private ChatDestinationInterceptor interceptor;

    @Test
    @DisplayName("멤버가 자기 방을 구독하면 통과한다")
    void 멤버_구독() {
        given(chatRoomQueryService.isMember(3L, 10L)).willReturn(true);

        Message<byte[]> message = frame(StompCommand.SUBSCRIBE, "/topic/chatrooms/3", MEMBER);

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
    }

    @Test
    @DisplayName("비멤버의 구독은 거부한다")
    void 비멤버_구독() {
        given(chatRoomQueryService.isMember(3L, 10L)).willReturn(false);

        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/chatrooms/3", MEMBER), null))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("와일드카드 구독은 거부한다 — 전 방 도청 차단")
    void 와일드카드_구독() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/chatrooms/*", MEMBER), null))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("알 수 없는 목적지 구독은 거부한다")
    void 미지의_목적지_구독() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/**", MEMBER), null))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("정확한 목적지로 보내면 통과한다 — 멤버십은 저장하는 쪽이 다시 본다")
    void 정상_전송() {
        Message<byte[]> message = frame(StompCommand.SEND, "/app/chatrooms/3", MEMBER);

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
    }

    @Test
    @DisplayName("/topic 으로 직접 보내는 SEND 는 거부한다 — 저장·인가 우회 차단")
    void 토픽_직접_전송() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SEND, "/topic/chatrooms/3", MEMBER), null))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("허용 목적지 밖의 SEND 는 거부한다")
    void 다른_앱_목적지_전송() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SEND, "/app/chatrooms/3/typing", MEMBER), null))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("long 범위를 넘는 방 번호는 거부한다 — 숫자 변환 예외로 새지 않는다")
    void 과대_방_번호() {
        String destination = "/topic/chatrooms/99999999999999999999";

        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, destination, MEMBER), null))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("CONNECT 없이 온 SUBSCRIBE 는 거부한다 — 사용자 없는 프레임")
    void 인증_없는_구독() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/topic/chatrooms/3", null), null))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("CONNECT 없이 온 SEND 도 거부한다")
    void 인증_없는_전송() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.SEND, "/app/chatrooms/3", null), null))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("안 쓰는 명령은 거부한다")
    void 미사용_명령() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.BEGIN, null, MEMBER), null))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("하트비트(명령 없는 프레임)는 통과시킨다 — 막으면 정상 연결이 끊긴다")
    void 하트비트() {
        StompHeaderAccessor accessor = StompHeaderAccessor.createForHeartbeat();
        Message<byte[]> message = MessageBuilder.createMessage(new byte[] {'\n'}, accessor.getMessageHeaders());

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
    }

    @Test
    @DisplayName("CONNECT·UNSUBSCRIBE·DISCONNECT 는 통과시킨다")
    void 통과하는_명령들() {
        for (StompCommand command : List.of(StompCommand.CONNECT, StompCommand.UNSUBSCRIBE, StompCommand.DISCONNECT)) {
            Message<byte[]> message = frame(command, null, MEMBER);

            assertThat(interceptor.preSend(message, null)).isSameAs(message);
        }
    }

    private Message<byte[]> frame(StompCommand command, String destination, Principal user) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setLeaveMutable(true);
        if (destination != null) {
            accessor.setDestination(destination);
        }
        accessor.setUser(user);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
