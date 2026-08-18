package com.ssafy.secome.timeline.domain;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

/**
 * 연혁의 한 구간. **월요일 00:00 부터 일요일 24:00 까지, 한국 시각 기준**이다.
 *
 * <p>시각은 전부 UTC 로 저장돼 있어서, 변환 없이 주를 나누면 월요일 오전 9시 이전에 일어난 일이
 * 지난주로 밀린다. 그 환산을 아는 곳을 여기 하나로 둔다.
 *
 * <p>{@code start} 는 항상 월요일이다. 아무 날짜나 넣지 못하게 막고, 만드는 길은 정적 팩토리뿐이다.
 */
public record TimelinePeriod(LocalDate start) {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    public TimelinePeriod {
        if (start.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new IllegalArgumentException("구간 시작은 월요일이어야 한다: " + start);
        }
    }

    /** 그 순간이 속한 구간. 한국 시각으로 옮긴 뒤 그 주 월요일을 찾는다. */
    public static TimelinePeriod containing(Instant at) {
        return containingKoreaDate(at.atZone(KOREA).toLocalDate());
    }

    /** 이미 한국 시각으로 읽은 날짜가 속한 구간. */
    public static TimelinePeriod containingKoreaDate(LocalDate koreaDate) {
        return new TimelinePeriod(koreaDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
    }

    public TimelinePeriod next() {
        return new TimelinePeriod(start.plusWeeks(1));
    }

    public TimelinePeriod previous() {
        return new TimelinePeriod(start.minusWeeks(1));
    }

    /** 구간의 시작 순간(포함). 조회 범위의 아래끝이다. */
    public Instant startsAt() {
        return start.atStartOfDay(KOREA).toInstant();
    }

    /** 다음 구간의 시작 순간(제외). 조회는 {@code [startsAt, endsAt)} 로 한다. */
    public Instant endsAt() {
        return next().startsAt();
    }

    /**
     * 이 구간이 이미 시작됐는가.
     *
     * <p>제안(FORECAST)을 덮어써도 되는지 가르는 기준이다 — 아직 오지 않은 구간의 제안은 최신으로
     * 갈아끼우지만, **한 번 도래한 구간의 제안은 채점의 기준선이라 얼린다.**
     */
    public boolean hasArrivedBy(Instant now) {
        return !now.isBefore(startsAt());
    }

    /** "2026-07-27 ~ 2026-08-02". AI 에 보내는 구간 표기이자 화면 라벨이다. */
    public String label() {
        return start + " ~ " + start.plusDays(6);
    }
}
