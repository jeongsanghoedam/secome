package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentTreeNode;
import com.ssafy.secome.folder.application.FolderNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 프로젝트 문서 트리의 한 칸. 폴더와 문서가 같은 모양으로 섞여 있어 프론트가 재귀 렌더 하나로 그릴 수 있다.
 * 문서는 자식을 갖지 않으므로 {@code children} 이 항상 비어 있다.
 *
 * <p>{@code folderId} 는 노드 종류와 무관하게 "나를 담고 있는 폴더"다. 문서는 자식을 갖지 않아 부모 자리에
 * 폴더만 올 수 있으므로, 폴더의 상위 폴더와 문서의 소속 폴더가 같은 뜻이 된다.
 */
public record ProjectTreeResult(
        String type,
        UUID id,
        String title,
        UUID folderId,
        List<ProjectTreeResult> children
) {

    private static final String FOLDER = "FOLDER";
    private static final String DOCUMENT = "DOCUMENT";

    /**
     * 폴더 트리를 세우고 각 폴더 안에 그 폴더의 문서를 넣는다. 같은 깊이에서는 폴더가 먼저, 문서가 나중이다.
     * 폴더에 속하지 않은 문서(folderId 가 null)는 최상위로 올라온다.
     *
     * <p>ponytail: 폴더에 사이클(A→B→A)이 있으면 무한 재귀로 StackOverflow 가 난다. 지금은 parentId 가
     * 생성 시점에만 정해지고 바꾸는 API 가 없어 사이클이 만들어질 경로가 없다. <b>폴더 이동 API 를 만들 때
     * 자기 자신·자기 하위로의 이동을 반드시 막아야 한다</b>(명세상 FOLDER_003).
     */
    public static List<ProjectTreeResult> treeOf(List<FolderNode> folders, List<DocumentTreeNode> documents) {
        Map<UUID, List<FolderNode>> foldersByParent = folders.stream()
                .filter(folder -> folder.parentId() != null)
                .collect(Collectors.groupingBy(FolderNode::parentId));
        Map<UUID, List<DocumentTreeNode>> documentsByFolder = documents.stream()
                .filter(document -> document.folderId() != null)
                .collect(Collectors.groupingBy(DocumentTreeNode::folderId));
        Set<UUID> folderIds = folders.stream().map(FolderNode::id).collect(Collectors.toSet());

        // 부모가 이 목록에 없으면 루트로 올린다. 그러지 않으면 트리에서 통째로 사라진다.
        List<ProjectTreeResult> roots = new ArrayList<>(folders.stream()
                .filter(folder -> folder.parentId() == null || !folderIds.contains(folder.parentId()))
                .map(root -> toFolderResult(root, foldersByParent, documentsByFolder))
                .toList());
        roots.addAll(documents.stream()
                .filter(document -> document.folderId() == null || !folderIds.contains(document.folderId()))
                .map(ProjectTreeResult::toDocumentResult)
                .toList());

        return List.copyOf(roots);
    }

    private static ProjectTreeResult toFolderResult(
            FolderNode folder,
            Map<UUID, List<FolderNode>> foldersByParent,
            Map<UUID, List<DocumentTreeNode>> documentsByFolder
    ) {
        List<ProjectTreeResult> children = new ArrayList<>(
                foldersByParent.getOrDefault(folder.id(), List.of()).stream()
                        .map(child -> toFolderResult(child, foldersByParent, documentsByFolder))
                        .toList());
        children.addAll(documentsByFolder.getOrDefault(folder.id(), List.of()).stream()
                .map(ProjectTreeResult::toDocumentResult)
                .toList());

        return new ProjectTreeResult(FOLDER, folder.id(), folder.name(), folder.parentId(), List.copyOf(children));
    }

    private static ProjectTreeResult toDocumentResult(DocumentTreeNode document) {
        return new ProjectTreeResult(DOCUMENT, document.id(), document.title(), document.folderId(), List.of());
    }
}
