package com.ssafy.secome.ai.infrastructure;

import java.util.List;

// titles는 항상 요청 documentTitles의 부분집합 — 문자열 그대로 매칭에 써도 된다 (API.md 4.5)
public record RevisionDocumentResponse(List<String> titles) {
}
