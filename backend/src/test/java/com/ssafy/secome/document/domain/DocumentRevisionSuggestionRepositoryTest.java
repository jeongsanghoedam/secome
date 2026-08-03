package com.ssafy.secome.document.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import com.ssafy.secome.global.JpaConfig;

@DataJpaTest
@Import(JpaConfig.class)
class DocumentRevisionSuggestionRepositoryTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEETING_ID = 2L;
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Long REQUESTER_ID = 10L;

    @Autowired
    private DocumentRevisionSuggestionRepository suggestionRepository;

    @Test
    @DisplayName("PENDING/PROCESSING 제안이 있으면 true")
    void 진행중_제안_있음() {
        suggestionRepository.save(
                DocumentRevisionSuggestion.create(PROJECT_ID, MEETING_ID, DOCUMENT_ID, "원문", REQUESTER_ID));

        boolean exists = suggestionRepository.existsByMeetingIdAndStatusIn(
                MEETING_ID, List.of(RevisionStatus.PENDING, RevisionStatus.PROCESSING));

        assertThat(exists).isTrue();
    }

    @Test
    @DisplayName("완료/실패한 제안만 있으면 false — 새 잡을 만들 수 있다")
    void 진행중_제안_없음() {
        DocumentRevisionSuggestion completed =
                DocumentRevisionSuggestion.create(PROJECT_ID, MEETING_ID, DOCUMENT_ID, "원문", REQUESTER_ID);
        completed.complete("고친 전문");
        suggestionRepository.save(completed);

        boolean exists = suggestionRepository.existsByMeetingIdAndStatusIn(
                MEETING_ID, List.of(RevisionStatus.PENDING, RevisionStatus.PROCESSING));

        assertThat(exists).isFalse();
    }

    @Test
    @DisplayName("다른 회의의 진행중 제안은 세지 않는다")
    void 다른_회의는_무관() {
        suggestionRepository.save(
                DocumentRevisionSuggestion.create(PROJECT_ID, 999L, DOCUMENT_ID, "원문", REQUESTER_ID));

        boolean exists = suggestionRepository.existsByMeetingIdAndStatusIn(
                MEETING_ID, List.of(RevisionStatus.PENDING, RevisionStatus.PROCESSING));

        assertThat(exists).isFalse();
    }
}
