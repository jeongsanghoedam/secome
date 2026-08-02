package com.ssafy.secome.folder.application;

import com.ssafy.secome.folder.domain.Folder;
import com.ssafy.secome.folder.domain.FolderRepository;
import com.ssafy.secome.folder.domain.FolderTreeNode;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FolderService {

    private final FolderRepository folderRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMembershipReader projectMembershipReader;

    @Transactional
    public FolderResult createFolder(Long projectId, Long memberId, FolderCreateCommand command) {
        validateProjectExists(projectId);
        validateProjectMember(projectId, memberId);
        validateParentInSameProject(projectId, command.parentId());

        Folder folder = Folder.create(projectId, command.parentId(), command.name());

        return FolderResult.from(folderRepository.save(folder));
    }

    @Transactional
    public FolderResult moveFolder(UUID id, Long memberId, FolderMoveCommand command) {
        Folder folder = folderRepository.findById(id)
                .orElseThrow(() -> new FolderNotFoundException(id));

        validateProjectMember(folder.getProjectId(), memberId);
        validateParentInSameProject(folder.getProjectId(), command.parentId());
        validateNoCycle(id, command.parentId(), folder.getProjectId());

        folder.moveTo(command.parentId());

        return FolderResult.from(folder);
    }

    /**
     * 폴더 이름을 바꾼다. 위치는 건드리지 않으므로 사이클 검사가 필요 없다.
     * 이동과 같은 기준으로 프로젝트 멤버면 누구나 바꿀 수 있다 — 폴더에는 작성자가 없다.
     */
    @Transactional
    public FolderResult renameFolder(UUID id, Long memberId, FolderRenameCommand command) {
        Folder folder = folderRepository.findById(id)
                .orElseThrow(() -> new FolderNotFoundException(id));

        validateProjectMember(folder.getProjectId(), memberId);

        folder.rename(command.name());

        return FolderResult.from(folder);
    }

    /**
     * 자기 자신이나 자기 하위로 옮기면 트리에서 떨어져 나간 고리가 생기고, 트리 조립이 무한 재귀에 빠진다.
     * 새 부모에서 위로 거슬러 올라가다 자기 자신을 만나면 하위였다는 뜻이다.
     *
     * <p>프로젝트 폴더를 한 번에 읽어 메모리에서 거슬러 올라간다. 부모를 건건이 조회하면 깊이만큼 쿼리가 나가는데,
     * 트리 조회가 이미 쓰는 프로젝션이라 재사용하는 편이 싸다.
     *
     * <p>ponytail: 동시 이동 두 건("A 를 B 아래로"와 "B 를 A 아래로")이 서로 상대의 커밋 전 트리를 읽으면
     * 둘 다 검사를 통과해 DB 에 사이클이 남는다. 무한 재귀가 아니라 <b>그 서브트리가 트리 조회에서 조용히
     * 사라지는</b> 증상으로 나타난다 — 사이클에 낀 폴더는 루트도 아니고 어떤 루트에서도 도달되지 않기 때문이다.
     * 팀원 몇 명이 드래그 앤 드롭 하는 지금 규모에선 날 확률이 낮아 두지만, 실제로 나면 Folder 에 @Version 을
     * 얹어 낙관적 잠금으로 막는다.
     */
    private void validateNoCycle(UUID id, UUID newParentId, Long projectId) {
        if (newParentId == null) {
            return;
        }
        if (newParentId.equals(id)) {
            throw new FolderCycleException(id, newParentId);
        }

        Map<UUID, UUID> parentById = folderRepository.findTreeNodesByProjectId(projectId).stream()
                .filter(node -> node.parentId() != null)
                .collect(Collectors.toMap(FolderTreeNode::id, FolderTreeNode::parentId));

        for (UUID ancestor = parentById.get(newParentId); ancestor != null; ancestor = parentById.get(ancestor)) {
            if (ancestor.equals(id)) {
                throw new FolderCycleException(id, newParentId);
            }
        }
    }

    /**
     * 폴더를 지우면 하위 폴더와 그 안의 문서가 함께 사라진다(V11 의 ON DELETE CASCADE).
     * 되돌릴 수 없으므로 호출하는 쪽에서 사용자 확인을 받아야 한다.
     */
    @Transactional
    public void deleteFolder(UUID id, Long memberId) {
        Folder folder = folderRepository.findById(id)
                .orElseThrow(() -> new FolderNotFoundException(id));

        validateProjectMember(folder.getProjectId(), memberId);

        folderRepository.delete(folder);
    }

    /**
     * 이름이 keyword 로 시작하는 폴더를 전체 경로와 함께 찾는다. parentId 를 주면 그 폴더의
     * 모든 하위(깊이 무관)에서만 찾는다. 프로젝트당 폴더 수가 작아 인메모리로 조립한다.
     */
    public List<FolderSearchResult> searchFolders(Long projectId, Long memberId, String keyword, UUID parentId) {
        validateProjectExists(projectId);
        validateProjectMember(projectId, memberId);
        validateParentInSameProject(projectId, parentId);

        List<FolderTreeNode> nodes = folderRepository.findTreeNodesByProjectId(projectId);
        Map<UUID, FolderTreeNode> byId = nodes.stream()
                .collect(Collectors.toMap(FolderTreeNode::id, Function.identity()));

        String lowered = keyword.toLowerCase(Locale.ROOT);
        return nodes.stream()
                .filter(node -> node.name().toLowerCase(Locale.ROOT).startsWith(lowered))
                .filter(node -> parentId == null || isDescendantOf(node, parentId, byId))
                .map(node -> new FolderSearchResult(node.id(), node.name(), pathOf(node, byId)))
                .sorted(NAME_THEN_PATH)
                .toList();
    }

    // 이름순, 같은 이름이면 경로순 — 자동완성 목록이라 API 스펙의 예시 출력 순서를 따른다
    private static final Comparator<FolderSearchResult> NAME_THEN_PATH =
            Comparator.comparing(FolderSearchResult::name).thenComparing((a, b) -> {
                List<String> left = a.path();
                List<String> right = b.path();
                for (int i = 0; i < Math.min(left.size(), right.size()); i++) {
                    int cmp = left.get(i).compareTo(right.get(i));
                    if (cmp != 0) {
                        return cmp;
                    }
                }
                return Integer.compare(left.size(), right.size());
            });

    private boolean isDescendantOf(FolderTreeNode node, UUID ancestorId, Map<UUID, FolderTreeNode> byId) {
        UUID current = node.parentId();
        while (current != null) {
            if (current.equals(ancestorId)) {
                return true;
            }
            FolderTreeNode parent = byId.get(current);
            current = parent == null ? null : parent.parentId();
        }
        return false;
    }

    private List<String> pathOf(FolderTreeNode node, Map<UUID, FolderTreeNode> byId) {
        Deque<String> path = new ArrayDeque<>();
        FolderTreeNode current = node;
        while (current != null) {
            path.addFirst(current.name());
            current = current.parentId() == null ? null : byId.get(current.parentId());
        }
        return List.copyOf(path);
    }

    private void validateProjectExists(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ProjectNotFoundException(projectId);
        }
    }

    // 다른 프로젝트의 폴더를 부모로 붙이면 어느 쪽 트리에도 제대로 안 걸린다
    private void validateParentInSameProject(Long projectId, UUID parentId) {
        if (parentId != null && !folderRepository.existsByIdAndProjectId(parentId, projectId)) {
            throw new FolderNotFoundException(parentId);
        }
    }

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }
}
