package com.ssafy.secome.chat.application;

public record SendChatMessageCommand(Long chatRoomId, Long senderId, String content) {
}
