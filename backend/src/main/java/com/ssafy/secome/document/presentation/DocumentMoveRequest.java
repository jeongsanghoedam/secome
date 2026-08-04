package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentMoveCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record DocumentMoveRequest(
        @Schema(description = "옮길 대상 폴더 ID. null 이면 폴더 밖 최상위로 올라간다", nullable = true)
        UUID folderId
) {

    public DocumentMoveCommand toCommand() {
        return new DocumentMoveCommand(folderId);
    }
}
