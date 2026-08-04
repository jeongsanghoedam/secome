package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.document.domain.RevisionStatus;
import com.ssafy.secome.minutes.application.MeetingMinutesService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// @Transactional을 일부러 안 건다 — saveAll()이 자체 트랜잭션으로 커밋된 뒤에
// @Async 프로세서로 넘겨야, 프로세서가 다른 커넥션에서 커밋 전 행을 못 보는 사고를 막는다.
@Service
@RequiredArgsConstructor
public class DocumentRevisionJobService {

    // AI 서버가 20,000자 초과 본문을 422로 거절한다(ai/docs/API.md 4.6)
    private static final int MAX_CONTENT_LENGTH = 20_000;

    private final DocumentRepository documentRepository;
    private final DocumentRevisionSuggestionRepository suggestionRepository;
    private final ProjectMembershipReader projectMembershipReader;
    private final MeetingMinutesService meetingMinutesService;
    private final DocumentRevisionProcessor documentRevisionProcessor;

    public List<Long> createJob(
            Long projectId, Long meetingId, Long requesterId, DocumentRevisionJobCreateCommand command) {
        validateProjectMember(projectId, requesterId);
        meetingMinutesService.getMinutes(meetingId, requesterId);
        validateNoActiveJob(meetingId);

        // 이 호출에서 만드는 제안들을 한 잡으로 묶는 키 — 폴링이 "최신 잡"을 가리는 데 쓴다
        UUID jobId = UUID.randomUUID();
        List<DocumentRevisionSuggestion> suggestions = command.documentIds().stream()
                .map(documentId -> buildSuggestion(jobId, projectId, meetingId, requesterId, documentId))
                .toList();
        List<DocumentRevisionSuggestion> saved = suggestionRepository.saveAll(suggestions);

        saved.stream()
                .filter(suggestion -> suggestion.getStatus() == RevisionStatus.PENDING)
                .forEach(suggestion -> documentRevisionProcessor.process(suggestion.getId()));

        return saved.stream().map(DocumentRevisionSuggestion::getId).toList();
    }

    // 본문이 너무 길면 AI를 부르기 전에 바로 FAILED로 만든다 — 나머지 문서는 정상 진행
    private DocumentRevisionSuggestion buildSuggestion(
            UUID jobId, Long projectId, Long meetingId, Long requesterId, UUID documentId) {
        Document document = documentRepository.findById(documentId)
                .filter(d -> d.getProjectId().equals(projectId))
                .filter(d -> d.getCategory() != DocumentCategory.MEETING_NOTE)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));

        DocumentRevisionSuggestion suggestion = DocumentRevisionSuggestion.create(
                jobId, projectId, meetingId, documentId, document.getTitle(), document.getContent(), requesterId);

        String content = document.getContent();
        if (content != null && content.length() > MAX_CONTENT_LENGTH) {
            suggestion.fail("문서 본문이 너무 깁니다. " + MAX_CONTENT_LENGTH + "자 이하여야 합니다 (현재 "
                    + content.length() + "자).");
        }
        return suggestion;
    }

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }

    private void validateNoActiveJob(Long meetingId) {
        boolean active = suggestionRepository.existsByMeetingIdAndStatusIn(
                meetingId, List.of(RevisionStatus.PENDING, RevisionStatus.PROCESSING));
        if (active) {
            throw new DocumentRevisionAlreadyInProgressException(meetingId);
        }
    }
}
