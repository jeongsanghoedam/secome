package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMembershipReader projectMembershipReader;

    @Transactional
    public DocumentResult createDocument(
            Long projectId,
            Long authorId,
            DocumentCreateCommand command
    ) {
        validateProjectExists(projectId);
        validateProjectMember(projectId, authorId);
        validateParentInSameProject(projectId, command.parentId());

        Document document = Document.builder()
                .projectId(projectId)
                .category(command.category())
                .title(command.title())
                .content(command.content())
                .authorId(authorId)
                .meetingId(command.meetingId())
                .parentId(command.parentId())
                .build();

        return DocumentResult.from(documentRepository.save(document));
    }

    public List<DocumentResult> getDocuments(Long projectId, Long memberId, DocumentCategory category) {
        validateProjectExists(projectId);
        validateProjectMember(projectId, memberId);

        return documentRepository.findByProjectIdAndCategoryOrderByCreatedAtDesc(projectId, category)
                .stream()
                .map(DocumentResult::from)
                .toList();
    }

    public List<DocumentTreeResult> getDocumentTree(Long projectId, Long memberId) {
        validateProjectExists(projectId);
        validateProjectMember(projectId, memberId);

        return DocumentTreeResult.treeOf(documentRepository.findByProjectIdOrderByCreatedAtAsc(projectId));
    }

    // 프로젝트 멤버인 작성자 본인만 문서를 수정할 수 있다
    @Transactional
    public DocumentResult updateDocument(
            Long projectId,
            UUID id,
            Long memberId,
            DocumentUpdateCommand command
    ) {
        validateProjectExists(projectId);
        validateProjectMember(projectId, memberId);

        Document document = documentRepository.findByIdAndProjectId(id, projectId)
                .orElseThrow(() -> new DocumentNotFoundException(id));

        if (!document.isAuthor(memberId)) {
            throw new NotDocumentAuthorException(id, memberId);
        }

        document.update(command.category(), command.title(), command.content());

        return DocumentResult.from(document);
    }

    private void validateProjectExists(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new NotFoundException("존재하지 않는 프로젝트입니다: " + projectId);
        }
    }

    // 다른 프로젝트의 문서를 부모로 붙이면 어느 쪽 트리에도 제대로 안 걸린다
    private void validateParentInSameProject(Long projectId, UUID parentId) {
        if (parentId != null && documentRepository.findByIdAndProjectId(parentId, projectId).isEmpty()) {
            throw new DocumentNotFoundException(parentId);
        }
    }

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }
}
