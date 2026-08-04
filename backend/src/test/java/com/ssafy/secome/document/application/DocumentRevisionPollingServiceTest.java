package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.document.domain.RevisionStatus;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentRevisionPollingServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEETING_ID = 2L;
    private static final Long REQUESTER_ID = 10L;
    private static final UUID JOB_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Mock
    private DocumentRevisionSuggestionRepository suggestionRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @InjectMocks
    private DocumentRevisionPollingService documentRevisionPollingService;

    @Test
    @DisplayName("최신 잡의 제안 목록을 반환한다")
    void 폴링_성공() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        DocumentRevisionSuggestion latest = suggestion();
        given(suggestionRepository.findFirstByMeetingIdOrderByCreatedAtDesc(MEETING_ID))
                .willReturn(Optional.of(latest));
        given(suggestionRepository.findByJobIdOrderByCreatedAtAsc(JOB_ID)).willReturn(List.of(latest));

        List<DocumentRevisionSuggestionResult> result =
                documentRevisionPollingService.getSuggestions(PROJECT_ID, MEETING_ID, REQUESTER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).documentTitle()).isEqualTo("제목");
    }

    @Test
    @DisplayName("이 회의에 만들어진 잡이 아예 없으면 빈 배열")
    void 폴링_잡_없음() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(suggestionRepository.findFirstByMeetingIdOrderByCreatedAtDesc(MEETING_ID))
                .willReturn(Optional.empty());

        List<DocumentRevisionSuggestionResult> result =
                documentRevisionPollingService.getSuggestions(PROJECT_ID, MEETING_ID, REQUESTER_ID);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("PENDING/PROCESSING인 제안은 본문 필드가 null이다")
    void 폴링_진행중_본문_숨김() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        DocumentRevisionSuggestion pending = suggestion();
        given(suggestionRepository.findFirstByMeetingIdOrderByCreatedAtDesc(MEETING_ID))
                .willReturn(Optional.of(pending));
        given(suggestionRepository.findByJobIdOrderByCreatedAtAsc(JOB_ID)).willReturn(List.of(pending));

        List<DocumentRevisionSuggestionResult> result =
                documentRevisionPollingService.getSuggestions(PROJECT_ID, MEETING_ID, REQUESTER_ID);

        assertThat(result.get(0).status()).isEqualTo(RevisionStatus.PENDING);
        assertThat(result.get(0).originalContent()).isNull();
        assertThat(result.get(0).suggestedContent()).isNull();
    }

    @Test
    @DisplayName("COMPLETED인 제안은 원문·제안 본문을 그대로 보여준다")
    void 폴링_완료_본문_노출() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        DocumentRevisionSuggestion completed = suggestion();
        completed.complete("고친 전문");
        given(suggestionRepository.findFirstByMeetingIdOrderByCreatedAtDesc(MEETING_ID))
                .willReturn(Optional.of(completed));
        given(suggestionRepository.findByJobIdOrderByCreatedAtAsc(JOB_ID)).willReturn(List.of(completed));

        List<DocumentRevisionSuggestionResult> result =
                documentRevisionPollingService.getSuggestions(PROJECT_ID, MEETING_ID, REQUESTER_ID);

        assertThat(result.get(0).originalContent()).isEqualTo("원문");
        assertThat(result.get(0).suggestedContent()).isEqualTo("고친 전문");
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 조회 자체를 안 하고 막힌다")
    void 폴링_멤버_아님() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(false);

        assertThatThrownBy(() -> documentRevisionPollingService.getSuggestions(PROJECT_ID, MEETING_ID, REQUESTER_ID))
                .isInstanceOf(NotProjectMemberException.class);

        verifyNoInteractions(suggestionRepository);
    }

    private DocumentRevisionSuggestion suggestion() {
        return DocumentRevisionSuggestion.create(
                JOB_ID, PROJECT_ID, MEETING_ID, DOCUMENT_ID, "제목", "원문", REQUESTER_ID);
    }
}
