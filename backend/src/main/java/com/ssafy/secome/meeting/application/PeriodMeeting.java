package com.ssafy.secome.meeting.application;

import java.time.Instant;

/**
 * 다른 도메인이 보는 회의 한 건. {@code Meeting} 엔티티를 넘기지 않으려고 좁혀 둔 표현이다 —
 * 엔티티를 그대로 주면 회의의 필드 하나 바꿀 때 받는 쪽이 같이 깨진다.
 */
public record PeriodMeeting(Long id, String title, Instant startAt) {
}
