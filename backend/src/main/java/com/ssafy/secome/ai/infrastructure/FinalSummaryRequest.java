package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.SectionSummaryData;
import com.ssafy.secome.ai.application.TranscriptInput;
import java.util.List;

// POST /ai/meetings/final-summary 요청 (ai/docs/API.md 4.4). RAG를 안 써서 memberId/
// projectId가 필요 없다 — finalize()와 다른 점.
public record FinalSummaryRequest(
        String meetingTitle,
        String purpose,
        String decisionGoal,
        List<SectionSummaryData> sectionSummaries,
        List<TranscriptInput> transcripts,
        List<String> referenceDocuments) {

    public FinalSummaryRequest {
        purpose = purpose == null ? "" : purpose;
        decisionGoal = decisionGoal == null ? "" : decisionGoal;
        sectionSummaries = sectionSummaries == null ? List.of() : sectionSummaries;
        transcripts = transcripts == null ? List.of() : transcripts;
        referenceDocuments = referenceDocuments == null ? List.of() : referenceDocuments;
    }
}
