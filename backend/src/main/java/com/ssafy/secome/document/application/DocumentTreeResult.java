package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.Document;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** 문서 하나와 그 하위 트리. application 이 내보내는 계층 표현. */
public record DocumentTreeResult(UUID id, String title, UUID parentId, List<DocumentTreeResult> children) {

    /**
     * 프로젝트의 전체 문서를 부모-자식 트리로 엮는다. 문서 수만큼만 순회한다.
     * ponytail: 사이클(A→B→A)이 있으면 무한 재귀. parentId 를 바꾸는 API 가 생기면 그때 방어한다.
     */
    public static List<DocumentTreeResult> treeOf(List<Document> documents) {
        Map<UUID, List<Document>> childrenByParent = documents.stream()
                .filter(document -> document.getParentId() != null)
                .collect(Collectors.groupingBy(Document::getParentId));
        Set<UUID> ids = documents.stream().map(Document::getId).collect(Collectors.toSet());

        // 부모가 이 목록에 없는 문서도 루트로 올린다. 그러지 않으면 트리에서 통째로 사라진다.
        return documents.stream()
                .filter(document -> document.getParentId() == null || !ids.contains(document.getParentId()))
                .map(root -> toNode(root, childrenByParent))
                .toList();
    }

    private static DocumentTreeResult toNode(Document document, Map<UUID, List<Document>> childrenByParent) {
        List<DocumentTreeResult> children = childrenByParent.getOrDefault(document.getId(), List.of())
                .stream()
                .map(child -> toNode(child, childrenByParent))
                .toList();

        return new DocumentTreeResult(document.getId(), document.getTitle(), document.getParentId(), children);
    }
}
