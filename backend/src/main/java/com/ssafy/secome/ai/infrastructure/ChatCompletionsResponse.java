package com.ssafy.secome.ai.infrastructure;

/**
 * POST /ai/chat/completions 응답. 필드가 하나뿐이다.
 *
 * <p>이름이 {@code summary} 인 것은 그쪽 스펙이 그렇기 때문이고, 실제로는 챗봇 답변이다. 이 이름은
 * 이 record 밖으로 나가지 않는다 — 우리 API 는 {@code answer} 로 낸다.
 */
public record ChatCompletionsResponse(String summary) {
}
