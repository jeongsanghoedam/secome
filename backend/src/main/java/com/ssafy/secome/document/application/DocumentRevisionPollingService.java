package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentRevisionPollingService {

    private final DocumentRevisionSuggestionRepository suggestionRepository;
    private final ProjectMembershipReader projectMembershipReader;

    // 이 회의의 최신 잡(jobId)에 속한 제안만 돌려준다 — 끝난 예전 잡과 안 섞이게
    public List<DocumentRevisionSuggestionResult> getSuggestions(Long projectId, Long meetingId, Long requesterId) {
        validateProjectMember(projectId, requesterId);

        return suggestionRepository.findFirstByMeetingIdOrderByCreatedAtDesc(meetingId)
                .map(DocumentRevisionSuggestion::getJobId)
                .map(suggestionRepository::findByJobIdOrderByCreatedAtAsc)
                .orElse(List.of())
                .stream()
                .map(DocumentRevisionSuggestionResult::from)
                .toList();
    }

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }
}
