package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentRenameCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DocumentRenameRequest(
        @Schema(description = "바꿔 넣을 문서 제목")
        @NotBlank(message = "제목은 필수 입력값입니다.")
        @Size(max = 300, message = "제목은 300자를 넘을 수 없습니다.")
        String title
) {

    public DocumentRenameCommand toCommand() {
        return new DocumentRenameCommand(title);
    }
}
