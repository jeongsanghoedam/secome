package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.SectionSummaryData;
import com.ssafy.secome.ai.application.TranscriptInput;
import java.util.List;

// POST /ai/meetings/finalize 요청 (ai/docs/API.md 4.7). memberId는 반드시
// @AuthenticationPrincipal에서 받은 값을 쓴다 — 요청자가 보낸 값을 그대로 넘기지 않는다.
public record FinalizeMeetingRequest(
        Long memberId,
        Long projectId,
        String meetingTitle,
        List<SectionSummaryData> sectionSummaries,
        List<TranscriptInput> transcripts) {

    public FinalizeMeetingRequest {
        sectionSummaries = sectionSummaries == null ? List.of() : sectionSummaries;
        transcripts = transcripts == null ? List.of() : transcripts;
    }
}
