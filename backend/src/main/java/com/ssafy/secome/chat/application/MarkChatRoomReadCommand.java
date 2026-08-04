package com.ssafy.secome.chat.application;

public record MarkChatRoomReadCommand(Long chatRoomId, Long memberId, Long lastReadMessageId) {
}
