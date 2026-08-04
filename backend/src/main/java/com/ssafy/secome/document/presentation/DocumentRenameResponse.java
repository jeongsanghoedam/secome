package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** 이름 변경 결과. 사이드바 노드 하나를 갱신하는 데 필요한 만큼만 담는다 — 이동 응답과 같은 모양. */
public record DocumentRenameResponse(
        UUID id,
        @Schema(description = "문서가 속한 폴더 ID. 폴더 밖 최상위면 null", nullable = true)
        UUID folderId,
        String title
) {
    public static DocumentRenameResponse from(DocumentResult document) {
        return new DocumentRenameResponse(document.id(), document.folderId(), document.title());
    }
}
