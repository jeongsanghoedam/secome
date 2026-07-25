package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.document.dto.DocumentCreateRequest;
import com.ssafy.secome.document.dto.DocumentCreateResponse;
import com.ssafy.secome.document.dto.DocumentListResponse;
import com.ssafy.secome.document.dto.DocumentUpdateRequest;
import com.ssafy.secome.document.dto.DocumentUpdateResponse;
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
    public DocumentCreateResponse createDocument(
            Long projectId,
            Long authorId,
            DocumentCreateRequest request
    ) {
        validateProjectExists(projectId);
        validateProjectMember(projectId, authorId);

        Document document = Document.builder()
                .projectId(projectId)
                .category(request.category())
                .title(request.title())
                .content(request.content())
                .authorId(authorId)
                .meetingId(request.meetingId())
                .build();

        Document savedDocument = documentRepository.save(document);

        return DocumentCreateResponse.from(savedDocument);
    }

    public List<DocumentListResponse> getDocuments(Long projectId, Long memberId, DocumentCategory category) {
        validateProjectExists(projectId);
        validateProjectMember(projectId, memberId);

        return documentRepository
                .findByProjectIdAndCategoryOrderByCreatedAtDesc(projectId, category)
                .stream()
                .map(DocumentListResponse::from)
                .toList();
    }

    // 프로젝트 멤버인 작성자 본인만 문서를 수정할 수 있다
    @Transactional
    public DocumentUpdateResponse updateDocument(
            Long projectId,
            UUID documentId,
            Long memberId,
            DocumentUpdateRequest request
    ) {
        validateProjectExists(projectId);
        validateProjectMember(projectId, memberId);

        Document document = documentRepository.findByIdAndProjectId(documentId, projectId)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));

        if (!document.isAuthor(memberId)) {
            throw new NotDocumentAuthorException(documentId, memberId);
        }

        document.update(request.category(), request.title(), request.content());

        return DocumentUpdateResponse.from(document);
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
