package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.document.domain.RevisionStatus;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentRevisionApplyService {

    private final DocumentRevisionSuggestionRepository suggestionRepository;
    private final DocumentRepository documentRepository;
    private final ProjectMembershipReader projectMembershipReader;

    // 작성자가 아니어도 프로젝트 멤버면 누구나 승인할 수 있다 — 회의 결과 반영은 참석자 전체의 몫
    @Transactional
    public void apply(Long projectId, Long suggestionId, Long requesterId) {
        validateProjectMember(projectId, requesterId);

        DocumentRevisionSuggestion suggestion = suggestionRepository.findById(suggestionId)
                .filter(s -> s.getProjectId().equals(projectId))
                .orElseThrow(() -> new DocumentRevisionSuggestionNotFoundException(suggestionId));

        if (suggestion.getStatus() != RevisionStatus.COMPLETED) {
            throw new DocumentRevisionNotCompletedException(suggestionId);
        }

        Document document = documentRepository.findById(suggestion.getDocumentId())
                .orElseThrow(() -> new DocumentNotFoundException(suggestion.getDocumentId()));

        // 검토하는 사이 다른 사람이 문서를 편집했다면, 요청 시점 본문 기준인 이 제안을
        // 덮어쓰면 그 편집이 사라진다 — 막고 재요청을 유도한다
        if (!Objects.equals(suggestion.getOriginalContent(), document.getContent())) {
            throw new DocumentRevisionConflictException(suggestionId);
        }

        // AI 응답도 저장 포맷도 마크다운이라(ADR 0017) 변환 없이 그대로 넣는 것이 맞다.
        document.update(document.getCategory(), document.getTitle(), suggestion.getSuggestedContent());
        suggestion.apply();
    }

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }
}
