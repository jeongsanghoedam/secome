package com.ssafy.secome.document.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.domain.DocumentCategory;
import java.time.LocalDateTime;
import java.util.UUID;

public record DocumentUpdateResponse(
        UUID id,
        DocumentCategory category,
        String title,
        String content,
        Long authorId,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime updatedAt
) {
    public static DocumentUpdateResponse from(DocumentResult document) {
        return new DocumentUpdateResponse(
                document.id(),
                document.category(),
                document.title(),
                document.content(),
                document.authorId(),
                document.createdAt(),
                document.updatedAt()
        );
    }
}
