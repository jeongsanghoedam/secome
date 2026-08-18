package com.ssafy.secome.ai.infrastructure;

// POST /ai/meetings/session-transcribe 요청. audioUrl 은 시간 제한이 걸린 서명 주소로,
// ai 서버는 저장소 자격증명 없이 이 주소로 내려받기만 한다.
public record SessionTranscribeRequest(String audioUrl, String language) {
}
