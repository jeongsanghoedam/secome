package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentUpdateCommand;
import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DocumentUpdateRequest(
        @NotNull(message = "카테고리는 필수 입력값입니다.")
        DocumentCategory category,

        @NotBlank(message = "제목은 필수 입력값입니다.")
        @Size(max = Document.TITLE_MAX_LENGTH, message = "제목은 300자를 넘을 수 없습니다.")
        String title,

        @NotBlank(message = "내용은 필수 입력값입니다.")
        String content
) {

    public DocumentUpdateCommand toCommand() {
        return new DocumentUpdateCommand(category, title, content);
    }
}
