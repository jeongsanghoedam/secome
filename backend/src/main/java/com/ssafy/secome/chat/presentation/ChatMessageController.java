package com.ssafy.secome.chat.presentation;

import com.ssafy.secome.chat.application.SendChatMessageCommand;
import com.ssafy.secome.chat.application.SendChatMessageService;
import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class ChatMessageController {

    private final SendChatMessageService sendChatMessageService;

    /**
     * 클라이언트가 {@code /app/chatrooms/{id}} 로 SEND 하면 호출된다. 보낸 사람은 요청 본문이
     * 아니라 연결에 붙은 Principal 에서 꺼낸다 — 본문에서 받으면 위조할 수 있다.
     *
     * <p>여기서 예외가 나면 그 메시지만 버려지고 연결은 유지된다(인터셉터 거부는 연결째 끊긴다).
     */
    @MessageMapping("/chatrooms/{chatRoomId}")
    public void send(@DestinationVariable Long chatRoomId,
                     @Valid @Payload ChatMessageRequest request,
                     Principal principal) {
        sendChatMessageService.send(
                new SendChatMessageCommand(chatRoomId, Long.valueOf(principal.getName()), request.content()));
    }
}
