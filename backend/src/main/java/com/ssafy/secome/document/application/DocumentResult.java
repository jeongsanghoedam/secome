package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import java.time.LocalDateTime;
import java.util.UUID;

/** 엔티티가 presentation 까지 넘어가지 않도록, application 이 내보내는 문서 표현. */
public record DocumentResult(
        UUID id,
        Long projectId,
        DocumentCategory category,
        String title,
        String content,
        Long authorId,
        Long meetingId,
        UUID folderId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static DocumentResult from(Document document) {
        return new DocumentResult(
                document.getId(),
                document.getProjectId(),
                document.getCategory(),
                document.getTitle(),
                document.getContent(),
                document.getAuthorId(),
                document.getMeetingId(),
                document.getFolderId(),
                document.getCreatedAt(),
                document.getUpdatedAt()
        );
    }
}
