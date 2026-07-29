package com.ssafy.secome.folder.application;

import com.ssafy.secome.folder.domain.FolderRepository;
import java.util.List;
import java.util.UUID;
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
}
