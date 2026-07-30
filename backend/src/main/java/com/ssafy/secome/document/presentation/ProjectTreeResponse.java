package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.ProjectTreeResult;
import java.util.List;
import java.util.UUID;

/**
 * 트리의 한 칸. 폴더와 문서가 같은 모양이라 프론트가 {@code type} 으로 아이콘만 갈아끼우면 된다.
 * 문서는 자식을 갖지 않으므로 {@code children} 이 항상 빈 배열이다.
 */
public record ProjectTreeResponse(
        String type,
        UUID id,
        String title,
        UUID parentId,
        List<ProjectTreeResponse> children
) {
    public static ProjectTreeResponse from(ProjectTreeResult node) {
        return new ProjectTreeResponse(
                node.type(),
                node.id(),
                node.title(),
                node.parentId(),
                node.children().stream().map(ProjectTreeResponse::from).toList()
        );
    }
}
