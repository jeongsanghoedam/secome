package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentUpdateCommand;
import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DocumentUpdateRequest(
        @NotNull(message = "카테고리는 필수 입력값입니다.")
        DocumentCategory category,

        @NotBlank(message = "제목은 필수 입력값입니다.")
        @Size(max = Document.TITLE_MAX_LENGTH, message = "제목은 300자를 넘을 수 없습니다.")
        String title,

        // 본문 저장 포맷은 마크다운 하나다(ADR 0017) — 태그로 시작하는 HTML 본문은 경계에서 거른다.
        @NotBlank(message = "내용은 필수 입력값입니다.")
        @Pattern(regexp = "(?s)(?!\\s*<[a-zA-Z!/]).*", message = "본문은 마크다운이어야 합니다. HTML 은 저장할 수 없습니다.")
        String content
) {

    public DocumentUpdateCommand toCommand() {
        return new DocumentUpdateCommand(category, title, content);
    }
}
