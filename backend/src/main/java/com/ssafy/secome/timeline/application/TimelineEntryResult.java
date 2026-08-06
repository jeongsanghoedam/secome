package com.ssafy.secome.timeline.application;

import com.ssafy.secome.timeline.domain.EntryKind;
import com.ssafy.secome.timeline.domain.TimelineEntry;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 연혁의 한 칸을 화면이 읽는 모양.
 *
 * <p>{@code body} 는 저장된 AI 응답 JSON <b>원본 문자열</b>이다. 여기서 파싱하지 않는다 —
 * 뜯었다 다시 조립하면 AI 가 준 필드가 조용히 빠질 수 있다 (ADR 0020). JSON 으로 내보내는
 * 책임은 응답 DTO 가 진다.
 *
 * <p>{@code links} 도 같은 이유로 문자열 그대로다. {@code FORECAST} 칸은 null 이다 —
 * 아직 일어나지 않은 일이라 근거가 없다.
 */
public record TimelineEntryResult(
        LocalDate periodStart,
        EntryKind kind,
        String headline,
        int meetingCount,
        int decisionCount,
        int appliedRevisionCount,
        int openIssueCount,
        int resolvedCount,
        Instant generatedAt,
        String body,
        String links) {

    public static TimelineEntryResult from(TimelineEntry entry) {
        return new TimelineEntryResult(
                entry.getPeriodStart(),
                entry.getKind(),
                entry.getHeadline(),
                entry.getMeetingCount(),
                entry.getDecisionCount(),
                entry.getAppliedRevisionCount(),
                entry.getOpenIssueCount(),
                entry.getResolvedCount(),
                entry.getGeneratedAt(),
                entry.getBody(),
                entry.getLinks());
    }
}
