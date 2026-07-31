package com.ssafy.secome.folder.presentation;

import com.ssafy.secome.folder.application.FolderMoveCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record FolderMoveRequest(
        @Schema(description = "새 상위 폴더 ID. null 이면 최상위로 올라간다", nullable = true)
        UUID parentId
) {

    public FolderMoveCommand toCommand() {
        return new FolderMoveCommand(parentId);
    }
}
