package com.ssafy.secome.ai.infrastructure;

// content는 고친 문서 전문 — 변경이 없으면 원문과 (거의) 같은 내용이 돌아온다 (API.md 4.6)
public record RevisionSuggestResponse(String title, String content) {
}
