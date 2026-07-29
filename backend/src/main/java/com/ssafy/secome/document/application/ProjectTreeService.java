package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.folder.application.FolderReader;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 프로젝트의 폴더와 문서를 하나의 트리로 조립한다.
 * 폴더가 계층을 갖고 문서는 폴더를 가리키기만 하므로(docs/adr/0011), 두 목록을 한 번씩 읽어 메모리에서 엮는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectTreeService {

    private final DocumentRepository documentRepository;
    private final FolderReader folderReader;
    private final ProjectRepository projectRepository;
    private final ProjectMembershipReader projectMembershipReader;

    public List<ProjectTreeResult> getProjectTree(Long projectId, Long memberId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ProjectNotFoundException(projectId);
        }
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }

        return ProjectTreeResult.treeOf(
                folderReader.nodesOf(projectId),
                documentRepository.findTreeNodesByProjectId(projectId)
        );
    }
}
