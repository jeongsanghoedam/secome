package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.document.dto.DocumentCreateRequest;
import com.ssafy.secome.document.dto.DocumentCreateResponse;
import com.ssafy.secome.document.dto.DocumentListResponse;
import com.ssafy.secome.global.error.CustomException;
import com.ssafy.secome.global.error.ErrorCode;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final ProjectRepository projectRepository;

    @Transactional
    public DocumentCreateResponse createDocument(
            Long projectId,
            Long authorId,
            DocumentCreateRequest request
    ) {
        validateProjectExists(projectId);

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

    public List<DocumentListResponse> getDocuments(Long projectId, DocumentCategory category) {
        validateProjectExists(projectId);

        return documentRepository
                .findByProjectIdAndCategoryOrderByCreatedAtDesc(projectId, category)
                .stream()
                .map(DocumentListResponse::from)
                .toList();
    }

    private void validateProjectExists(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new CustomException(ErrorCode.COMMON_004);
        }
    }
}
