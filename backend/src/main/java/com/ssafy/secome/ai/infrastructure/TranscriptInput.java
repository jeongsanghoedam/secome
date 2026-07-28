package com.ssafy.secome.ai.infrastructure;

// STT 발화 1건. AI 서버 스키마와 필드명을 정확히 맞춘다 (ai/docs/API.md 3절).
public record TranscriptInput(
        String speaker,
        String content,
        String spokenAt) {
}
