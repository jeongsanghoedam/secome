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

        Document document = Document.builder()
                .projectId(projectId)
                .category(command.category())
                .title(command.title())
                .content(command.content())
                .authorId(authorId)
                .meetingId(command.meetingId())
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

    // projectId 없이 문서 ID만으로 조회하므로, 멤버 검증은 문서에 달린 projectId 로 한다
    public DocumentResult getDocument(UUID id, Long memberId) {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new DocumentNotFoundException(id));

        validateProjectMember(document.getProjectId(), memberId);

        return DocumentResult.from(document);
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

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }
}
