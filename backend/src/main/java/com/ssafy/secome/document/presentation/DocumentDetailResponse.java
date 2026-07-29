package com.ssafy.secome.document.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.domain.DocumentCategory;
import java.time.LocalDateTime;
import java.util.UUID;

public record DocumentDetailResponse(
        UUID id,
        Long projectId,
        DocumentCategory category,
        String title,
        String content,
        Long authorId,
        Long meetingId,
        UUID folderId,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime updatedAt
) {
    public static DocumentDetailResponse from(DocumentResult document) {
        return new DocumentDetailResponse(
                document.id(),
                document.projectId(),
                document.category(),
                document.title(),
                document.content(),
                document.authorId(),
                document.meetingId(),
                document.folderId(),
                document.createdAt(),
                document.updatedAt()
        );
    }
}
