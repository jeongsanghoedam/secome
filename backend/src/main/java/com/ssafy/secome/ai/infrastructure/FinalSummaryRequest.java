package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.TranscribedUtterance;
import java.util.List;

// POST /ai/meetings/final-summary 요청 (ai/docs/API.md 4.2). 필드가 utterances 하나뿐이다 —
// 회의 제목·목적은 모델이 대화에서 추론하고, AI 서버는 DB를 보지 않는다. 옛 이름 transcripts로
// 보내면 utterances 누락으로 422다.
public record FinalSummaryRequest(List<TranscribedUtterance> utterances) {
}
