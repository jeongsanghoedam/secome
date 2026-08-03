package com.ssafy.secome.meeting.domain;

import java.time.Instant;

/**
 * 발화 하나를 회의 관점에서 본 것 — 어느 안건(세션)에서 나왔는지를 함께 들고 있다.
 *
 * <p>조회 전용이다. {@link SessionUtterance} 는 자기가 속한 세션을 모른다(대화기록 → 녹음 →
 * 세션으로 세 다리 건너야 한다). 대화 로그는 안건별로 읽으므로 그 결과를 여기서 한 줄로 만든다.
 */
public record MeetingUtterance(Long id, Long sessionId, Instant spokenAt, Instant endedAt, String text) {}
