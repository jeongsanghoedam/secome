package com.ssafy.secome.ai.infrastructure;

// finalize()가 RAG로 참고한 기존 문서 1건.
public record ReferencedDocument(
        String title,
        String category) {
}
