package com.ssafy.secome.chat.presentation;

import jakarta.validation.constraints.NotNull;

public record MarkReadRequest(@NotNull Long lastReadMessageId) {
}
