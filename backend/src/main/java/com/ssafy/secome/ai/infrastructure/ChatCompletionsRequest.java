package com.ssafy.secome.ai.infrastructure;

// POST /ai/chat/completions 요청 (ai/docs/API.md 4.1). 필드는 이 셋뿐이고, 정의되지 않은 필드는
// 그쪽 Pydantic 이 조용히 버린다 — 옛 스펙의 context·outputFormat 을 보내도 422가 나지 않으니
// 필드를 잘못 보내도 티가 안 난다. 이름을 바꿀 때 주의할 것.
public record ChatCompletionsRequest(String userPrompt, Long memberId, Long projectId) {
}
