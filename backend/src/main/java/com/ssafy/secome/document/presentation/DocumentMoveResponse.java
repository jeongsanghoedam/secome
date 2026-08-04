package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** 이동 결과. 옮겨진 위치를 확인하는 용도라 본문·카테고리는 담지 않는다. */
public record DocumentMoveResponse(
        UUID id,
        @Schema(description = "옮겨진 뒤의 폴더 ID. 폴더 밖 최상위면 null", nullable = true)
        UUID folderId,
        String title
) {
    public static DocumentMoveResponse from(DocumentResult document) {
        return new DocumentMoveResponse(document.id(), document.folderId(), document.title());
    }
}
