package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentCreateCommand;
import com.ssafy.secome.document.domain.DocumentCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record DocumentCreateRequest(
        @NotNull(message = "카테고리는 필수 입력값입니다.")
        DocumentCategory category,

        @NotBlank(message = "제목은 필수 입력값입니다.")
        String title,

        @NotBlank(message = "내용은 필수 입력값입니다.")
        String content,

        Long meetingId,

        UUID folderId
) {

    public DocumentCreateCommand toCommand() {
        return new DocumentCreateCommand(category, title, content, meetingId, folderId);
    }
}
