package com.ssafy.secome.folder.application;

import com.ssafy.secome.folder.domain.Folder;
import com.ssafy.secome.folder.domain.FolderRepository;
import com.ssafy.secome.folder.domain.FolderTreeNode;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.Map;
import java.util.UUID;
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
