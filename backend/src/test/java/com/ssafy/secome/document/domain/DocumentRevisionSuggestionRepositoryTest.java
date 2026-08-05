package com.ssafy.secome.document.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.global.JpaConfig;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(JpaConfig.class)
class DocumentRevisionSuggestionRepositoryTest {

    private static final UUID JOB_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final Long PROJECT_ID = 1L;
    private static final Long MEETING_ID = 2L;
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Long REQUESTER_ID = 10L;

    @Autowired
    private DocumentRevisionSuggestionRepository suggestionRepository;

    @Test
    @DisplayName("PENDING/PROCESSING 제안이 있으면 true")
    void 진행중_제안_있음() {
        suggestionRepository.save(suggestion(JOB_ID, MEETING_ID));

        boolean exists = suggestionRepository.existsByMeetingIdAndStatusIn(
                MEETING_ID, List.of(RevisionStatus.PENDING, RevisionStatus.PROCESSING));

        assertThat(exists).isTrue();
    }

    @Test
    @DisplayName("완료/실패한 제안만 있으면 false — 새 잡을 만들 수 있다")
    void 진행중_제안_없음() {
        DocumentRevisionSuggestion completed = suggestion(JOB_ID, MEETING_ID);
        completed.complete("고친 전문");
        suggestionRepository.save(completed);

        boolean exists = suggestionRepository.existsByMeetingIdAndStatusIn(
                MEETING_ID, List.of(RevisionStatus.PENDING, RevisionStatus.PROCESSING));

        assertThat(exists).isFalse();
    }

    @Test
    @DisplayName("다른 회의의 진행중 제안은 세지 않는다")
    void 다른_회의는_무관() {
        suggestionRepository.save(suggestion(JOB_ID, 999L));

        boolean exists = suggestionRepository.existsByMeetingIdAndStatusIn(
                MEETING_ID, List.of(RevisionStatus.PENDING, RevisionStatus.PROCESSING));

        assertThat(exists).isFalse();
    }

    @Test
    @DisplayName("findFirstByMeetingIdOrderByCreatedAtDesc()는 가장 최근 제안을 돌려준다 — 그 jobId가 최신 잡이다")
    void 최신_제안_조회() {
        suggestionRepository.saveAndFlush(suggestion(JOB_ID, MEETING_ID));
        UUID laterJobId = UUID.randomUUID();
        suggestionRepository.saveAndFlush(suggestion(laterJobId, MEETING_ID));

        Optional<DocumentRevisionSuggestion> latest =
                suggestionRepository.findFirstByMeetingIdOrderByCreatedAtDesc(MEETING_ID);

        assertThat(latest).isPresent();
        assertThat(latest.get().getJobId()).isEqualTo(laterJobId);
    }

    @Test
    @DisplayName("회의에 제안이 없으면 빈 값")
    void 최신_제안_없음() {
        Optional<DocumentRevisionSuggestion> latest =
                suggestionRepository.findFirstByMeetingIdOrderByCreatedAtDesc(MEETING_ID);

        assertThat(latest).isEmpty();
    }

    @Test
    @DisplayName("findByJobIdOrderByCreatedAtAsc()는 같은 잡의 제안만 돌려준다")
    void 잡_전체_조회() {
        suggestionRepository.save(suggestion(JOB_ID, MEETING_ID));
        suggestionRepository.save(suggestion(JOB_ID, MEETING_ID));
        suggestionRepository.save(suggestion(UUID.randomUUID(), MEETING_ID));

        List<DocumentRevisionSuggestion> result = suggestionRepository.findByJobIdOrderByCreatedAtAsc(JOB_ID);

        assertThat(result).hasSize(2);
        assertThat(result).allMatch(s -> s.getJobId().equals(JOB_ID));
    }

    private DocumentRevisionSuggestion suggestion(UUID jobId, Long meetingId) {
        return DocumentRevisionSuggestion.create(
                jobId, PROJECT_ID, meetingId, DOCUMENT_ID, "제목", "원문", REQUESTER_ID);
    }
}
