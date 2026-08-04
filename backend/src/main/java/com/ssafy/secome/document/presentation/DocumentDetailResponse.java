package com.ssafy.secome.document.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.document.application.DocumentDetailResult;
import com.ssafy.secome.document.application.DocumentResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record DocumentDetailResponse(
        UUID id,
        Long projectId,
        @Schema(description = "문서 카테고리",
                allowableValues = {"PLANNING", "MEETING_NOTE", "SPECIFICATION", "RETROSPECTIVE", "OTHER"})
        String category,
        String title,
        String content,
        Long authorId,
        UUID folderId,
        @Schema(description = "최상위부터 담긴 폴더까지의 경로. 최상위 문서면 빈 배열")
        List<FolderPathSegmentResponse> folderPath,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime updatedAt
) {

    /** 경로 조각. 화면이 조각마다 링크를 걸어야 해서 이름과 id 를 함께 준다. */
    public record FolderPathSegmentResponse(UUID id, String name) {
    }

    public static DocumentDetailResponse from(DocumentDetailResult detail) {
        DocumentResult document = detail.document();

        return new DocumentDetailResponse(
                document.id(),
                document.projectId(),
                document.category().name(),
                document.title(),
                document.content(),
                document.authorId(),
                document.folderId(),
                detail.folderPath().stream()
                        .map(segment -> new FolderPathSegmentResponse(segment.id(), segment.name()))
                        .toList(),
                document.createdAt(),
                document.updatedAt()
        );
    }
}
