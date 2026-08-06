package com.ssafy.secome.timeline.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TimelinePeriodTest {

    // 한국 시각 2026-08-03(월) 00:00 = UTC 2026-08-02(일) 15:00.
    // UTC 로 주를 나누면 이 구간의 앞 9시간이 통째로 지난주로 밀린다.
    private static final Instant KOREA_MONDAY_START = Instant.parse("2026-08-02T15:00:00Z");
    private static final LocalDate MONDAY = LocalDate.of(2026, 8, 3);

    @Test
    @DisplayName("한국 시각 월요일 새벽은 그 주 구간에 들어간다 — UTC 로는 아직 일요일이다")
    void 월요일_새벽이_그_주에_들어간다() {
        Instant mondayEarlyMorning = Instant.parse("2026-08-02T15:30:00Z"); // KST 8/3 00:30

        assertThat(TimelinePeriod.containing(mondayEarlyMorning).start()).isEqualTo(MONDAY);
    }

    @Test
    @DisplayName("한국 시각 일요일 밤은 아직 그 주 구간이다")
    void 일요일_밤이_같은_주에_남는다() {
        Instant sundayNight = Instant.parse("2026-08-09T14:30:00Z"); // KST 8/9 23:30

        assertThat(TimelinePeriod.containing(sundayNight).start()).isEqualTo(MONDAY);
    }

    @Test
    @DisplayName("한국 시각으로 자정을 넘기면 다음 구간이다")
    void 자정을_넘기면_다음_구간이다() {
        Instant nextMonday = Instant.parse("2026-08-09T15:00:00Z"); // KST 8/10 00:00

        assertThat(TimelinePeriod.containing(nextMonday).start()).isEqualTo(MONDAY.plusWeeks(1));
    }

    @Test
    @DisplayName("구간의 경계는 한국 시각 자정이다")
    void 경계가_한국_시각_자정이다() {
        TimelinePeriod period = new TimelinePeriod(MONDAY);

        assertThat(period.startsAt()).isEqualTo(KOREA_MONDAY_START);
        assertThat(period.endsAt()).isEqualTo(Instant.parse("2026-08-09T15:00:00Z"));
    }

    @Test
    @DisplayName("월요일이 아닌 날짜로는 구간을 만들 수 없다")
    void 월요일이_아니면_거절한다() {
        assertThatThrownBy(() -> new TimelinePeriod(LocalDate.of(2026, 8, 5)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("아무 날짜나 그 주 월요일로 맞춰진다")
    void 아무_날짜나_월요일로_맞춘다() {
        assertThat(TimelinePeriod.containingKoreaDate(LocalDate.of(2026, 8, 5)).start()).isEqualTo(MONDAY);
        assertThat(TimelinePeriod.containingKoreaDate(MONDAY).start()).isEqualTo(MONDAY);
    }

    @Test
    @DisplayName("구간 시작 순간부터 도래한 것으로 본다 — 제안을 얼리는 기준이다")
    void 시작_순간부터_도래로_본다() {
        TimelinePeriod period = new TimelinePeriod(MONDAY);

        assertThat(period.hasArrivedBy(KOREA_MONDAY_START.minusSeconds(1))).isFalse();
        assertThat(period.hasArrivedBy(KOREA_MONDAY_START)).isTrue();
    }

    @Test
    @DisplayName("도래한 구간의 제안만 얼어붙는다")
    void 도래한_구간의_제안만_얼어붙는다() {
        Instant beforeArrival = KOREA_MONDAY_START.minusSeconds(1);

        assertThat(entryOf(EntryKind.FORECAST).isFrozenAt(KOREA_MONDAY_START)).isTrue();
        assertThat(entryOf(EntryKind.FORECAST).isFrozenAt(beforeArrival)).isFalse();
        // 요약은 도래 여부와 무관하다 — 명시적 재생성 요청으로 다시 만들 수 있다
        assertThat(entryOf(EntryKind.ACTUAL).isFrozenAt(KOREA_MONDAY_START)).isFalse();
    }

    private static TimelineEntry entryOf(EntryKind kind) {
        return TimelineEntry.create(1L, new TimelinePeriod(MONDAY), kind,
                new TimelineContent("머리말", "{}", null), TimelineCounts.none(), KOREA_MONDAY_START);
    }

    @Test
    @DisplayName("라벨은 월요일부터 일요일까지다")
    void 라벨이_한_주를_가리킨다() {
        assertThat(new TimelinePeriod(MONDAY).label()).isEqualTo("2026-08-03 ~ 2026-08-09");
    }
}
