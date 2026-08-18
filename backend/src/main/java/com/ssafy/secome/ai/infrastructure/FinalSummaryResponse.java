package com.ssafy.secome.ai.infrastructure;

// POST /ai/meetings/final-summary 응답. finalize()와 달리 회의록 markdown 하나뿐이라
// 헤딩 파싱이 필요 없다.
public record FinalSummaryResponse(String finalSummary) {
}
