package com.ssafy.secome.document.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.domain.DocumentCategory;
import java.time.LocalDateTime;
import java.util.UUID;

public record DocumentListResponse(
        UUID id,
        DocumentCategory category,
        String title,
        Long authorId,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime createdAt
) {
    public static DocumentListResponse from(DocumentResult document) {
        return new DocumentListResponse(
                document.id(),
                document.category(),
                document.title(),
                document.authorId(),
                document.createdAt()
        );
    }
}
