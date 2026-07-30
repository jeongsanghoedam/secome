package com.ssafy.secome.folder.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.folder.application.FolderResult;
import java.time.LocalDateTime;
import java.util.UUID;

public record FolderCreateResponse(
        UUID id,
        Long projectId,
        UUID parentId,
        String name,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime createdAt
) {
    public static FolderCreateResponse from(FolderResult folder) {
        return new FolderCreateResponse(
                folder.id(),
                folder.projectId(),
                folder.parentId(),
                folder.name(),
                folder.createdAt()
        );
    }
}
