package com.ssafy.secome.document.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.document.application.DocumentResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;

public record DocumentUpdateResponse(
        UUID id,
        Long projectId,
        @Schema(description = "문서 카테고리",
                allowableValues = {"PLANNING", "MEETING_NOTE", "SPECIFICATION", "RETROSPECTIVE", "OTHER"})
        String category,
        String title,
        String content,
        Long authorId,
        UUID folderId,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime updatedAt
) {
    public static DocumentUpdateResponse from(DocumentResult document) {
        return new DocumentUpdateResponse(
                document.id(),
                document.projectId(),
                document.category().name(),
                document.title(),
                document.content(),
                document.authorId(),
                document.folderId(),
                document.createdAt(),
                document.updatedAt()
        );
    }
}
