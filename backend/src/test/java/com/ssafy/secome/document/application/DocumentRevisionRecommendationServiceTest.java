package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.secome.ai.application.DocumentRevisionAiService;
import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.minutes.application.MeetingMinutesNotFoundException;
import com.ssafy.secome.minutes.application.MeetingMinutesResult;
import com.ssafy.secome.minutes.application.MeetingMinutesService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentRevisionRecommendationServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEETING_ID = 2L;
    private static final Long REQUESTER_ID = 10L;

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @Mock
    private MeetingMinutesService meetingMinutesService;

    @Mock
    private DocumentRevisionAiService documentRevisionAiService;

    @InjectMocks
    private DocumentRevisionRecommendationService documentRevisionRecommendationService;

    @Test
    @DisplayName("MEETING_NOTE를 뺀 문서 제목을 AI에 보내고, 추천된 제목의 문서만 돌려준다")
    void 갱신_대상_추천_성공() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());

        Document spec = document(DocumentCategory.SPECIFICATION, "API 명세서");
        Document planning = document(DocumentCategory.PLANNING, "기획서");
        Document meetingNote = document(DocumentCategory.MEETING_NOTE, "회의록");
        given(documentRepository.findByProjectIdAndCategoryOrderByCreatedAtDesc(PROJECT_ID, null))
                .willReturn(List.of(spec, planning, meetingNote));
        given(documentRevisionAiService.recommendTitlesToRevise(
                "회의록 내용", List.of("API 명세서", "기획서"), REQUESTER_ID))
                .willReturn(List.of("API 명세서"));

        List<DocumentRevisionRecommendationResult> result =
                documentRevisionRecommendationService.recommend(PROJECT_ID, MEETING_ID, REQUESTER_ID);

        assertThat(result).extracting(DocumentRevisionRecommendationResult::title).containsExactly("API 명세서");
    }

    @Test
    @DisplayName("회의록을 뺀 후보 문서가 없으면 AI를 부르지 않고 빈 배열을 돌려준다")
    void 갱신_대상_추천_후보_없음() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());
        given(documentRepository.findByProjectIdAndCategoryOrderByCreatedAtDesc(PROJECT_ID, null))
                .willReturn(List.of(document(DocumentCategory.MEETING_NOTE, "회의록")));

        List<DocumentRevisionRecommendationResult> result =
                documentRevisionRecommendationService.recommend(PROJECT_ID, MEETING_ID, REQUESTER_ID);

        assertThat(result).isEmpty();
        verifyNoInteractions(documentRevisionAiService);
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 회의록 조회도 하지 않고 막힌다")
    void 갱신_대상_추천_멤버_아님() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(false);

        assertThatThrownBy(() -> documentRevisionRecommendationService.recommend(PROJECT_ID, MEETING_ID, REQUESTER_ID))
                .isInstanceOf(NotProjectMemberException.class);

        verifyNoInteractions(meetingMinutesService, documentRevisionAiService);
        verify(documentRepository, never()).findByProjectIdAndCategoryOrderByCreatedAtDesc(any(), any());
    }

    @Test
    @DisplayName("회의록이 아직 없으면 MeetingMinutesNotFoundException이 그대로 전파된다")
    void 갱신_대상_추천_회의록_없음() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID))
                .willThrow(new MeetingMinutesNotFoundException(MEETING_ID));

        assertThatThrownBy(() -> documentRevisionRecommendationService.recommend(PROJECT_ID, MEETING_ID, REQUESTER_ID))
                .isInstanceOf(MeetingMinutesNotFoundException.class);

        verifyNoInteractions(documentRepository, documentRevisionAiService);
    }

    private Document document(DocumentCategory category, String title) {
        return Document.builder()
                .projectId(PROJECT_ID)
                .category(category)
                .title(title)
                .content("내용")
                .authorId(REQUESTER_ID)
                .build();
    }

    private MeetingMinutesResult minutes() {
        return new MeetingMinutesResult(100L, MEETING_ID, "회의록 제목", "회의록 내용", REQUESTER_ID, Instant.now());
    }
}
