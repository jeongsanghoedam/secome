package com.ssafy.secome.folder.application;

import com.ssafy.secome.folder.domain.FolderRepository;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 다른 도메인이 folder 에서 읽는 것을 담는 창구. 반환은 application 표현으로 좁혀
 * 호출자가 Folder 엔티티에 묶이지 않게 한다. 필요한 것이 생기면 좁은 메서드를 하나씩 추가한다.
 */
@Component
@RequiredArgsConstructor
public class FolderReader {

    private final FolderRepository folderRepository;

    public boolean existsInProject(UUID folderId, Long projectId) {
        return folderRepository.existsByIdAndProjectId(folderId, projectId);
    }

    public List<FolderNode> nodesOf(Long projectId) {
        return folderRepository.findTreeNodesByProjectId(projectId).stream()
                .map(node -> new FolderNode(node.id(), node.parentId(), node.name()))
                .toList();
    }

    /**
     * 최상위부터 {@code folderId} 까지의 경로. {@code folderId} 가 null 이거나 이 프로젝트에 없으면 빈 리스트다.
     *
     * <p>프로젝트 폴더를 한 번에 읽어 메모리에서 거슬러 올라간다 — 부모를 건건이 조회하면 깊이만큼 쿼리가 나간다.
     */
    public List<FolderPathSegment> pathOf(UUID folderId, Long projectId) {
        if (folderId == null) {
            return List.of();
        }

        Map<UUID, FolderNode> byId = nodesOf(projectId).stream()
                .collect(Collectors.toMap(FolderNode::id, Function.identity()));

        Deque<FolderPathSegment> path = new ArrayDeque<>();
        // 방문 기록 — DB 에 사이클이 남은 경우(FolderService.validateNoCycle 주석 참고) 무한 루프를 막는다.
        Set<UUID> visited = new HashSet<>();
        for (FolderNode node = byId.get(folderId); node != null && visited.add(node.id()); ) {
            path.addFirst(new FolderPathSegment(node.id(), node.name()));
            node = node.parentId() == null ? null : byId.get(node.parentId());
        }
        return List.copyOf(path);
    }
}
