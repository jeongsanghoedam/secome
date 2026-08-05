package com.ssafy.secome.graph.application;

import com.ssafy.secome.document.domain.DocumentCategory;
import java.util.UUID;

/**
 * 그래프의 점 하나. id 는 "타입:원본ID" 형식이라 타입이 달라도 충돌하지 않는다.
 * refId 는 클릭 라우팅용 원본 ID — DOCUMENT 는 문서 UUID, MINUTES 는 meetingId 다.
 * category/folderId 는 DOCUMENT 에만 있고 나머지 타입은 null.
 */
public record GraphNode(
        String id,
        GraphNodeType type,
        String label,
        DocumentCategory category,
        UUID folderId,
        String refId,
        int degree
) {
}
