package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentTreeNode;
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
    public static List<DocumentTreeResult> treeOf(List<DocumentTreeNode> nodes) {
        Map<UUID, List<DocumentTreeNode>> childrenByParent = nodes.stream()
                .filter(node -> node.parentId() != null)
                .collect(Collectors.groupingBy(DocumentTreeNode::parentId));
        Set<UUID> ids = nodes.stream().map(DocumentTreeNode::id).collect(Collectors.toSet());

        // 부모가 이 목록에 없는 문서도 루트로 올린다. 그러지 않으면 트리에서 통째로 사라진다.
        return nodes.stream()
                .filter(node -> node.parentId() == null || !ids.contains(node.parentId()))
                .map(root -> toResult(root, childrenByParent))
                .toList();
    }

    private static DocumentTreeResult toResult(
            DocumentTreeNode node,
            Map<UUID, List<DocumentTreeNode>> childrenByParent
    ) {
        List<DocumentTreeResult> children = childrenByParent.getOrDefault(node.id(), List.of())
                .stream()
                .map(child -> toResult(child, childrenByParent))
                .toList();

        return new DocumentTreeResult(node.id(), node.title(), node.parentId(), children);
    }
}
