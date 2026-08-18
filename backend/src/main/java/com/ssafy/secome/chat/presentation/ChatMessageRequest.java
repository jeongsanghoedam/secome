package com.ssafy.secome.chat.presentation;

import com.ssafy.secome.chat.domain.ChatMessage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatMessageRequest(@NotBlank @Size(max = ChatMessage.MAX_CONTENT_LENGTH) String content) {
}
