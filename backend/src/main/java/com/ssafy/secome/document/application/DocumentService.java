package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.folder.application.FolderNotFoundException;
import com.ssafy.secome.folder.application.FolderReader;
import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.meeting.application.MeetingReferenceReader;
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
    private final FolderReader folderReader;
    private final MeetingReferenceReader meetingReferenceReader;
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
        validateFolderInSameProject(projectId, command.folderId());

        Document document = Document.builder()
                .projectId(projectId)
                .category(command.category())
                .title(command.title())
                .content(command.content())
                .authorId(authorId)
                .folderId(command.folderId())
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

    /**
     * 상세 조회에 폴더 경로를 얹어 준다. 화면이 브레드크럼 하나 때문에 프로젝트 트리 전체를 따로 받지
     * 않게 하려는 것이다. 문서 조회 1건 + 폴더 목록 1건으로 끝난다.
     */
    public DocumentDetailResult getDocumentDetail(UUID id, Long memberId) {
        DocumentResult document = getDocument(id, memberId);

        return new DocumentDetailResult(
                document,
                folderReader.pathOf(document.folderId(), document.projectId())
        );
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

    /**
     * 문서를 영구 삭제한다. 경로에 projectId 가 없으므로 권한은 문서에 저장된 projectId 로 판단한다.
     * 작성자 본인 또는 그 프로젝트의 리더만 지울 수 있다 — 수정(작성자만)보다 넓다.
     */
    @Transactional
    public void deleteDocument(UUID id, Long memberId) {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new DocumentNotFoundException(id));

        validateProjectMember(document.getProjectId(), memberId);
        validateAuthorOrLeader(document, memberId);
        validateNotReferencedByMeeting(id);

        documentRepository.delete(document);
    }

    /**
     * 문서를 다른 폴더로 옮긴다. 경로에 projectId 가 없으므로 권한은 문서에 저장된 projectId 로 판단한다.
     * 수정(작성자만)과 달리 프로젝트 멤버면 누구나 옮길 수 있다 — 위치는 내용이 아니라 팀의 정리 방식이다.
     */
    @Transactional
    public DocumentResult moveDocument(UUID id, Long memberId, DocumentMoveCommand command) {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new DocumentNotFoundException(id));

        validateProjectMember(document.getProjectId(), memberId);
        validateFolderInSameProject(document.getProjectId(), command.folderId());

        document.moveTo(command.folderId());

        return DocumentResult.from(document);
    }

    /**
     * meeting_reference_document 가 documents(id) 를 ON DELETE 옵션 없이 참조하므로, 참조된 문서를
     * 그냥 지우면 FK 위반이 500 으로 새어 나간다. 삭제를 막고 어떤 상황인지 알려주는 편이 낫다.
     *
     * <p>회의가 "이 문서를 참고했다"는 기록은 사용자 모르게 사라지면 되돌릴 수 없다. 휴지통(soft delete)이
     * 들어오면 행을 지우지 않게 되어 이 방어는 필요 없어진다.
     */
    private void validateNotReferencedByMeeting(UUID id) {
        if (meetingReferenceReader.isReferencedByMeeting(id)) {
            throw new DocumentReferencedByMeetingException(id);
        }
    }

    private void validateAuthorOrLeader(Document document, Long memberId) {
        if (document.isAuthor(memberId)) {
            return;
        }
        if (!projectMembershipReader.isLeader(document.getProjectId(), memberId)) {
            throw new NotDocumentAuthorException(document.getId(), memberId);
        }
    }

    private void validateProjectExists(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new NotFoundException("존재하지 않는 프로젝트입니다: " + projectId);
        }
    }

    // 다른 프로젝트의 폴더에 문서를 넣으면 어느 쪽 트리에도 제대로 안 걸린다
    private void validateFolderInSameProject(Long projectId, UUID folderId) {
        if (folderId != null && !folderReader.existsInProject(folderId, projectId)) {
            throw new FolderNotFoundException(folderId);
        }
    }

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }
}
