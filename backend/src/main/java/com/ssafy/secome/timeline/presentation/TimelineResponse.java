package com.ssafy.secome.timeline.presentation;

import com.fasterxml.jackson.annotation.JsonRawValue;
import com.ssafy.secome.timeline.application.TimelineEntryResult;
import com.ssafy.secome.timeline.domain.EntryKind;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 연혁 한 판. {@code entries} 는 {@code periodStart} 내림차순 — 화면이 최신 구간부터 훑는다. */
public record TimelineResponse(List<Entry> entries) {

    /**
     * 연혁의 한 칸.
     *
     * <p>{@code body} 는 저장은 문자열이지만 {@code @JsonRawValue} 로 <b>JSON 객체 그대로</b>
     * 나간다. 이스케이프된 문자열로 내보내면 프론트가 한 번 더 파싱해야 한다.
     *
     * <p>{@code links} 는 이 요약의 근거 — 그 구간의 회의록과 바뀐 문서의 ID·제목이다. 같은 이유로
     * JSON 객체 그대로 나간다. {@code documents[].title} 은 {@code body.changedDocs[].title} 과
     * 글자까지 같아서, 화면이 제목으로 둘을 맞춰 문서 변경 줄에 링크를 건다.
     *
     * <p>{@code FORECAST} 칸은 {@code body} 에 제안만 들어 있고 숫자가 전부 0, {@code links} 는
     * {@code null} 이다 — 셀 것도 근거로 걸 것도 아직 일어나지 않았다.
     */
    public record Entry(
            LocalDate periodStart,
            EntryKind kind,
            String headline,
            int meetingCount,
            int decisionCount,
            int appliedRevisionCount,
            int openIssueCount,
            int resolvedCount,
            Instant generatedAt,
            @JsonRawValue @Schema(type = "object") String body,
            @JsonRawValue @Schema(type = "object") String links
    ) {

        public static Entry from(TimelineEntryResult result) {
            return new Entry(
                    result.periodStart(),
                    result.kind(),
                    result.headline(),
                    result.meetingCount(),
                    result.decisionCount(),
                    result.appliedRevisionCount(),
                    result.openIssueCount(),
                    result.resolvedCount(),
                    result.generatedAt(),
                    result.body(),
                    result.links());
        }
    }

    public static TimelineResponse from(List<TimelineEntryResult> results) {
        return new TimelineResponse(results.stream().map(Entry::from).toList());
    }
}
