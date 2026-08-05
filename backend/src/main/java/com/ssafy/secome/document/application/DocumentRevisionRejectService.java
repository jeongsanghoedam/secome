package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.document.domain.RevisionStatus;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentRevisionRejectService {

    private final DocumentRevisionSuggestionRepository suggestionRepository;
    private final ProjectMembershipReader projectMembershipReader;

    // 문서는 손대지 않는다 — apply()와 달리 조회/충돌 확인이 필요 없어 DocumentRepository가 필요 없다
    @Transactional
    public void reject(Long projectId, Long suggestionId, Long requesterId) {
        validateProjectMember(projectId, requesterId);

        DocumentRevisionSuggestion suggestion = suggestionRepository.findById(suggestionId)
                .filter(s -> s.getProjectId().equals(projectId))
                .orElseThrow(() -> new DocumentRevisionSuggestionNotFoundException(suggestionId));

        if (suggestion.getStatus() != RevisionStatus.COMPLETED) {
            throw new DocumentRevisionNotCompletedException(suggestionId);
        }

        suggestion.reject();
    }

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }
}
