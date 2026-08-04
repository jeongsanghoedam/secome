package com.ssafy.secome.chat.presentation;

import com.ssafy.secome.chat.application.ChatRoomQueryService;
import com.ssafy.secome.chat.application.NotChatRoomMemberException;
import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * 목적지와 명령을 허용 목록으로 거른다. 인증({@code StompAuthInterceptor}) 다음에 등록해야
 * 사용자가 붙은 상태로 인가를 볼 수 있다.
 *
 * <p>"파싱 안 되면 통과"로 짜면 두 구멍이 뚫린다. ① 내장 브로커는 구독 매칭에 패턴을
 * 지원하므로 {@code /topic/chatrooms/*} 로 전 방을 도청할 수 있고, ② 클라이언트의
 * {@code /topic/**} SEND 를 그대로 중계하므로 컨트롤러·저장·인가를 우회한 가짜 메시지를
 * 뿌릴 수 있다. 그래서 기본 거부다.
 */
@Component
@RequiredArgsConstructor
public class ChatDestinationInterceptor implements ChannelInterceptor {

    // 자릿수를 18 로 조인다. 그냥 \d+ 면 long 범위를 넘는 숫자가 정규식을 통과해
    // NumberFormatException 으로 빠지고, 거부가 "예상 못 한 예외" 로그로 남는다.
    private static final Pattern SUBSCRIBE_OK = Pattern.compile("^/topic/chatrooms/(\\d{1,18})$");
    private static final Pattern SEND_OK = Pattern.compile("^/app/chatrooms/(\\d{1,18})$");

    private final ChatRoomQueryService chatRoomQueryService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        StompCommand command = (accessor == null) ? null : accessor.getCommand();

        if (command == null) {
            return message;   // 하트비트. 막으면 정상 연결이 주기적으로 끊긴다
        }
        switch (command) {
            case CONNECT, STOMP -> { }              // 인증은 StompAuthInterceptor 가 이미 했다
            case UNSUBSCRIBE, DISCONNECT -> { }     // 정리하는 프레임은 항상 허용
            case SUBSCRIBE -> verifySubscribe(accessor);
            case SEND -> verifySend(accessor);
            default -> throw new NotChatRoomMemberException("허용되지 않은 STOMP 명령: " + command);
        }
        return message;
    }

    private void verifySubscribe(StompHeaderAccessor accessor) {
        Long chatRoomId = chatRoomIdOf(SUBSCRIBE_OK, accessor.getDestination());
        Long memberId = memberIdOf(accessor.getUser());
        if (!chatRoomQueryService.isMember(chatRoomId, memberId)) {
            throw new NotChatRoomMemberException(chatRoomId, memberId);
        }
    }

    // 멤버십은 SendChatMessageService 가 저장 직전에 다시 본다. 여기서는 목적지만 거른다 —
    // 강퇴 직후처럼 그 사이에 멤버십이 사라질 수 있어서, 검증 지점은 저장하는 쪽이 진짜다.
    private void verifySend(StompHeaderAccessor accessor) {
        chatRoomIdOf(SEND_OK, accessor.getDestination());
        memberIdOf(accessor.getUser());
    }

    private Long chatRoomIdOf(Pattern allowed, String destination) {
        if (destination == null) {
            throw new NotChatRoomMemberException("목적지 없는 프레임");
        }
        Matcher matcher = allowed.matcher(destination);
        if (!matcher.matches()) {
            throw new NotChatRoomMemberException("허용되지 않은 목적지: " + destination);
        }
        return Long.valueOf(matcher.group(1));
    }

    /**
     * CONNECT 없이 SUBSCRIBE 를 던지는 클라이언트(프로토콜 위반)가 있으면 사용자가 없는
     * 프레임이 여기까지 온다. 기본 거부의 연장으로 명시적으로 막는다.
     */
    private Long memberIdOf(Principal user) {
        if (user == null) {
            throw new NotChatRoomMemberException("인증되지 않은 프레임");
        }
        return Long.valueOf(user.getName());
    }
}
