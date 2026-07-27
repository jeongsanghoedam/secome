package com.ssafy.secome.document.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.document.application.DocumentResult;
import java.time.LocalDateTime;
import java.util.UUID;

public record DocumentCreateResponse(
        UUID id,
        Long projectId,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime createdAt
) {
    public static DocumentCreateResponse from(DocumentResult document) {
        return new DocumentCreateResponse(
                document.id(),
                document.projectId(),
                document.createdAt()
        );
    }
}
