package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.ProjectTreeResult;
import java.util.List;
import java.util.UUID;

/**
 * 트리의 한 칸. 폴더와 문서가 같은 모양이라 프론트가 {@code type} 으로 아이콘만 갈아끼우면 된다.
 * 문서는 자식을 갖지 않으므로 {@code children} 이 항상 빈 배열이다.
 *
 * <p>{@code folderId} 는 노드 종류와 무관하게 <b>"나를 담고 있는 폴더"</b>다 — 폴더면 상위 폴더,
 * 문서면 소속 폴더. 문서 상세·목록 응답의 {@code folderId} 와 같은 뜻이라 이름을 맞췄다.
 */
public record ProjectTreeResponse(
        String type,
        UUID id,
        String title,
        UUID folderId,
        List<ProjectTreeResponse> children
) {
    public static ProjectTreeResponse from(ProjectTreeResult node) {
        return new ProjectTreeResponse(
                node.type(),
                node.id(),
                node.title(),
                node.folderId(),
                node.children().stream().map(ProjectTreeResponse::from).toList()
        );
    }
}
