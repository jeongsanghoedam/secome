package com.ssafy.secome.minutes.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

/**
 * {@code @SQLRestriction} 필터와 복구 네이티브 쿼리는 DB 계층에서 돌아서 Mockito 테스트로는
 * 검증되지 않는다 — 여기서만 확인된다. 문서·폴더의 {@code FolderSoftDeleteTest} 와 같은 방식.
 */
@DataJpaTest
class MinutesSoftDeleteTest {

    private static final Instant DELETED_AT = Instant.parse("2026-08-04T10:00:00Z");

    @Autowired
    private MeetingMinutesRepository meetingMinutesRepository;

    @Autowired
    private TestEntityManager entityManager;

    private void savedDeleted(Long meetingId) {
        MeetingMinutes minutes = meetingMinutesRepository.saveAndFlush(
                MeetingMinutes.create(meetingId, "1차 회의록", "본문", 1L));
        minutes.delete(DELETED_AT);
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("지운 회의록은 findByMeetingId 로 잡히지 않는다")
    void 삭제된_회의록은_조회에서_빠진다() {
        savedDeleted(10L);

        assertThat(meetingMinutesRepository.findByMeetingId(10L)).isEmpty();
    }

    @Test
    @DisplayName("복구하면 다시 보이고, 삭제 직전 내용이 그대로다")
    void 복구하면_다시_보인다() {
        savedDeleted(10L);

        int restored = meetingMinutesRepository.restoreByMeetingId(10L);

        assertThat(restored).isEqualTo(1);
        assertThat(meetingMinutesRepository.findByMeetingId(10L))
                .hasValueSatisfying(minutes -> {
                    assertThat(minutes.getTitle()).isEqualTo("1차 회의록");
                    assertThat(minutes.getDeletedAt()).isNull();
                });
    }

    @Test
    @DisplayName("살아 있는 회의록·없는 회의에는 복구가 0 을 돌려준다 — 서비스가 404 로 바꾼다")
    void 복구할_것이_없으면_영향_행이_없다() {
        meetingMinutesRepository.saveAndFlush(MeetingMinutes.create(10L, "1차 회의록", "본문", 1L));

        assertThat(meetingMinutesRepository.restoreByMeetingId(10L)).isZero();
        assertThat(meetingMinutesRepository.restoreByMeetingId(999L)).isZero();
    }

    @Test
    @DisplayName("상태 판별이 세 갈래를 맞게 돌려준다 — 없음 / 살아 있음 / 지워짐")
    void 상태_판별_세_갈래() {
        meetingMinutesRepository.saveAndFlush(MeetingMinutes.create(10L, "살아 있음", "본문", 1L));
        savedDeleted(20L);

        assertThat(meetingMinutesRepository.findDeletedFlagByMeetingId(999L)).isEmpty();
        assertThat(meetingMinutesRepository.findDeletedFlagByMeetingId(10L)).hasValue(false);
        assertThat(meetingMinutesRepository.findDeletedFlagByMeetingId(20L)).hasValue(true);
    }
}
