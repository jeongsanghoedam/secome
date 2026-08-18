package com.ssafy.secome.document.application;

import com.ssafy.secome.ai.application.DocumentRevisionAiService;
import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.minutes.application.MeetingMinutesResult;
import com.ssafy.secome.minutes.application.MeetingMinutesService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentRevisionRecommendationService {

    private final DocumentRepository documentRepository;
    private final ProjectMembershipReader projectMembershipReader;
    private final MeetingMinutesService meetingMinutesService;
    private final DocumentRevisionAiService documentRevisionAiService;

    // 회의록 + 프로젝트 문서 제목(회의록 제외)을 AI에 보내 고칠 문서를 추린다
    public List<DocumentRevisionRecommendationResult> recommend(Long projectId, Long meetingId, Long requesterId) {
        validateProjectMember(projectId, requesterId);
        MeetingMinutesResult minutes = meetingMinutesService.getMinutes(meetingId, requesterId);

        List<Document> candidates = documentRepository
                .findByProjectIdAndCategoryOrderByCreatedAtDesc(projectId, null)
                .stream()
                .filter(document -> document.getCategory() != DocumentCategory.MEETING_NOTE)
                .toList();

        // 추릴 대상이 없으면 AI를 부르지 않는다 — 빈 배열로 부르면 AI 서버가 422다
        if (candidates.isEmpty()) {
            return List.of();
        }

        List<String> recommendedTitles = documentRevisionAiService.recommendTitlesToRevise(
                minutes.content(),
                candidates.stream().map(Document::getTitle).toList(),
                requesterId);

        return candidates.stream()
                .filter(document -> recommendedTitles.contains(document.getTitle()))
                .map(DocumentRevisionRecommendationResult::from)
                .toList();
    }

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }
}
