package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.folder.application.FolderNode;
import com.ssafy.secome.folder.application.FolderReader;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 폴더를 휴지통으로 보내면서 하위 폴더와 그 안의 문서까지 함께 표시한다.
 *
 * <p><b>왜 document 패키지에 있나</b> — 폴더 삭제는 폴더와 문서 두 도메인에 걸친 일이다.
 * folder 쪽에 두면 {@code folder → document} 의존이 생겨, 이미 있는 {@code document → folder}
 * (FolderReader·FolderNode)와 순환이 된다(AGENTS.md 규칙 3). 기존 방향을 지키려면 조율하는 자리가
 * document 쪽에 있어야 한다. 폴더·문서를 함께 보는 일을 document 에서 맡는 것은
 * {@code ProjectTreeService} 가 이미 쓰는 방식이다.
 *
 * <p>V11 의 ON DELETE CASCADE 는 더 이상 타지 않는다 — 행을 지우지 않으니 FK 연쇄가 돌지 않는다.
 * 그래서 자손을 코드로 모아 한 번에 표시한다.
 */
@Service
@RequiredArgsConstructor
public class FolderDeletionService {

    private final FolderReader folderReader;
    private final DocumentRepository documentRepository;

    /**
     * 쿼리는 넷이다 — 권한 확인, 폴더 목록 읽기, 폴더 일괄 표시, 문서 일괄 표시.
     * 프로젝트 폴더를 통째로 읽어 메모리에서 훑는데, validateNoCycle·searchFolders·pathOf 가
     * 이미 쓰는 방식이라 새로 배울 것이 없다. 프로젝트당 폴더는 수십 개 규모다.
     */
    @Transactional
    public void deleteFolder(UUID folderId, Long memberId) {
        Long projectId = folderReader.projectIdOfDeletable(folderId, memberId);

        Set<UUID> targets = collectSelfAndDescendants(folderId, projectId);
        LocalDateTime deletedAt = LocalDateTime.now();

        folderReader.softDeleteAll(targets, deletedAt);
        documentRepository.softDeleteAllByFolderIds(targets, deletedAt);
    }

    /** 자신과 모든 자손 폴더의 id. 부모에서 자식 방향으로 훑어 내려간다. */
    private Set<UUID> collectSelfAndDescendants(UUID rootId, Long projectId) {
        Map<UUID, List<UUID>> childrenByParent = folderReader.nodesOf(projectId).stream()
                .filter(node -> node.parentId() != null)
                .collect(Collectors.groupingBy(
                        FolderNode::parentId,
                        Collectors.mapping(FolderNode::id, Collectors.toList())));

        Set<UUID> collected = new LinkedHashSet<>();
        Deque<UUID> pending = new ArrayDeque<>(List.of(rootId));
        // add 가 false 면 이미 담은 것 — DB 에 사이클이 남아 있어도 무한 루프에 빠지지 않는다.
        while (!pending.isEmpty()) {
            UUID current = pending.pop();
            if (!collected.add(current)) {
                continue;
            }
            pending.addAll(childrenByParent.getOrDefault(current, List.of()));
        }
        return collected;
    }
}
