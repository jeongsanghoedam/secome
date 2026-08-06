package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(MeetingPeriodReader.class)
class MeetingPeriodReaderTest {

    private static final Long PROJECT = 1L;
    private static final Instant FROM = Instant.parse("2026-08-02T15:00:00Z"); // KST 8/3(월) 00:00
    private static final Instant TO = Instant.parse("2026-08-09T15:00:00Z");   // KST 8/10(월) 00:00

    @Autowired
    private MeetingPeriodReader meetingPeriodReader;

    @Autowired
    private MeetingRepository meetingRepository;

    @Test
    @DisplayName("구간의 시작은 포함하고 끝은 포함하지 않는다 — 경계의 회의가 두 주에 들어가면 안 된다")
    void 구간은_반개구간이다() {
        save("시작 경계", FROM);
        save("구간 중간", Instant.parse("2026-08-05T01:00:00Z"));
        save("끝 경계", TO);

        List<String> titles = titlesIn(PROJECT);

        assertThat(titles).containsExactly("시작 경계", "구간 중간");
    }

    @Test
    @DisplayName("다른 프로젝트의 회의는 섞이지 않는다")
    void 프로젝트로_가른다() {
        save("내 회의", Instant.parse("2026-08-05T01:00:00Z"));
        meetingRepository.saveAndFlush(
                meeting(999L, "남의 회의", Instant.parse("2026-08-05T01:00:00Z")));

        assertThat(titlesIn(PROJECT)).containsExactly("내 회의");
    }

    @Test
    @DisplayName("시작 순서로 돌려준다")
    void 시작_순서로_준다() {
        save("나중", Instant.parse("2026-08-06T01:00:00Z"));
        save("먼저", Instant.parse("2026-08-04T01:00:00Z"));

        assertThat(titlesIn(PROJECT)).containsExactly("먼저", "나중");
    }

    @Test
    @DisplayName("회의가 없는 구간은 빈 목록이다")
    void 없으면_빈_목록() {
        assertThat(meetingPeriodReader.startedIn(PROJECT, FROM, TO)).isEmpty();
    }

    @Test
    @DisplayName("취소된 회의는 빠진다 — 진행 중 취소가 허용돼서 회의록이 붙은 취소 회의가 생길 수 있다")
    void 취소된_회의는_빠진다() {
        Instant startAt = Instant.parse("2026-08-05T01:00:00Z");
        save("살아 있는 회의", startAt);
        Meeting canceled = meetingRepository.saveAndFlush(meeting(PROJECT, "취소된 회의", startAt));
        canceled.cancel(startAt.plusSeconds(600));
        meetingRepository.saveAndFlush(canceled);

        assertThat(titlesIn(PROJECT)).containsExactly("살아 있는 회의");
    }

    private List<String> titlesIn(Long projectId) {
        return meetingPeriodReader.startedIn(projectId, FROM, TO).stream()
                .map(PeriodMeeting::title)
                .toList();
    }

    private void save(String title, Instant startAt) {
        meetingRepository.saveAndFlush(meeting(PROJECT, title, startAt));
    }

    // 생성 시각 검증(과거 금지)을 피하려고 기준 시각을 회의 직전으로 준다.
    private static Meeting meeting(Long projectId, String title, Instant startAt) {
        return Meeting.create(projectId, title, startAt, startAt.minusSeconds(3600));
    }
}
