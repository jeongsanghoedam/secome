package com.ssafy.secome.document.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.domain.DocumentCategory;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 목록 한 줄. 본문(content)은 담지 않는다 — 문서 수만큼 TEXT 를 실어 보내면 목록이 느려진다.
 * 본문이 필요하면 상세 조회를 쓴다.
 */
public record DocumentListResponse(
        UUID id,
        Long projectId,
        DocumentCategory category,
        String title,
        Long authorId,
        Long meetingId,
        UUID folderId,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime updatedAt
) {
    public static DocumentListResponse from(DocumentResult document) {
        return new DocumentListResponse(
                document.id(),
                document.projectId(),
                document.category(),
                document.title(),
                document.authorId(),
                document.meetingId(),
                document.folderId(),
                document.createdAt(),
                document.updatedAt()
        );
    }
}
