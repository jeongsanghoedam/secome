package com.ssafy.secome.document.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DocumentRevisionSuggestionTest {

    private static final UUID JOB_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final Long PROJECT_ID = 1L;
    private static final Long MEETING_ID = 2L;
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Long REQUESTER_ID = 10L;

    @Test
    @DisplayName("생성 직후는 PENDING이고 제목·원문 스냅샷을 담고 있다")
    void 생성_직후_PENDING() {
        DocumentRevisionSuggestion suggestion = DocumentRevisionSuggestion.create(
                JOB_ID, PROJECT_ID, MEETING_ID, DOCUMENT_ID, "API 명세서", "원문", REQUESTER_ID);

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.PENDING);
        assertThat(suggestion.getJobId()).isEqualTo(JOB_ID);
        assertThat(suggestion.getDocumentTitle()).isEqualTo("API 명세서");
        assertThat(suggestion.getOriginalContent()).isEqualTo("원문");
        assertThat(suggestion.getSuggestedContent()).isNull();
        assertThat(suggestion.getFailureReason()).isNull();
    }

    @Test
    @DisplayName("markProcessing()은 상태를 PROCESSING으로 바꾼다")
    void 처리중_표시() {
        DocumentRevisionSuggestion suggestion = suggestion();

        suggestion.markProcessing();

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.PROCESSING);
    }

    @Test
    @DisplayName("complete()는 고친 전문을 담고 COMPLETED로 바꾼다")
    void 완료_처리() {
        DocumentRevisionSuggestion suggestion = suggestion();

        suggestion.complete("고친 전문");

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.COMPLETED);
        assertThat(suggestion.getSuggestedContent()).isEqualTo("고친 전문");
    }

    @Test
    @DisplayName("fail()은 사유를 담고 FAILED로 바꾼다")
    void 실패_처리() {
        DocumentRevisionSuggestion suggestion = suggestion();

        suggestion.fail("본문이 너무 깁니다");

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.FAILED);
        assertThat(suggestion.getFailureReason()).isEqualTo("본문이 너무 깁니다");
    }

    @Test
    @DisplayName("apply()는 상태를 APPLIED로 바꾼다")
    void 적용_처리() {
        DocumentRevisionSuggestion suggestion = suggestion();
        suggestion.complete("고친 전문");

        suggestion.apply();

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.APPLIED);
    }

    @Test
    @DisplayName("reject()는 상태를 REJECTED로 바꾼다")
    void 거절_처리() {
        DocumentRevisionSuggestion suggestion = suggestion();
        suggestion.complete("고친 전문");

        suggestion.reject();

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.REJECTED);
    }

    private DocumentRevisionSuggestion suggestion() {
        return DocumentRevisionSuggestion.create(
                JOB_ID, PROJECT_ID, MEETING_ID, DOCUMENT_ID, "API 명세서", "원문", REQUESTER_ID);
    }
}
