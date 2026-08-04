package com.ssafy.secome.chat.application;

import com.ssafy.secome.chat.domain.ChatMessage;
import java.time.Instant;

/**
 * 실시간 브로드캐스트와 REST 과거 내역이 함께 쓰는 페이로드. 두 경로의 모양이 같아야
 * 프론트가 한 가지 방식으로 병합할 수 있다.
 */
public record ChatMessageResult(
        Long messageId,
        Long chatRoomId,
        Long senderId,
        String senderName,
        String senderProfileImageUrl,
        String content,
        Instant sentAt
) {

    public static ChatMessageResult of(ChatMessage message, SenderProfile sender) {
        return new ChatMessageResult(
                message.getId(),
                message.getChatRoomId(),
                message.getSenderId(),
                sender.name(),
                sender.profileImageUrl(),
                message.getContent(),
                message.getSentAt());
    }
}
