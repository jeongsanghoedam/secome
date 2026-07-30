package com.ssafy.secome.folder.application;

import com.ssafy.secome.folder.domain.Folder;
import com.ssafy.secome.folder.domain.FolderRepository;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.UUID;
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
