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
        String body) {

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
                entry.getBody());
    }
}
