package com.ssafy.secome.ai.infrastructure;

// POST /ai/documents/revision-suggest 요청 (ai/docs/API.md 4.6). content는 20,000자 이하여야
// 한다 — 호출부가 미리 걸러야 한다(넘으면 AI 서버가 422).
public record RevisionSuggestRequest(String title, String content, String meetingNote) {
}
