package com.ssafy.secome.ai.application;

/**
 * 어시스턴트에게 던지는 질문 한 건.
 *
 * <p>{@code memberId} 는 <b>인증 정보에서 온 값이어야 한다.</b> AI 서버에는 인증 필터가 없어
 * 요청 본문의 이 값만 보고 데이터를 내주므로, 클라이언트가 보낸 값을 그대로 넣으면 남의 프로젝트를
 * 들여다볼 수 있다.
 */
public record AssistantQuestion(Long projectId, Long memberId, String question) {

    /**
     * 요청 DTO 의 {@code @Size} 와 같은 값을 보게 하려고 상수로 둔다. 검증 자체는
     * {@code presentation} 이 한다 — 이 record 는 이미 검증된 값을 나르기만 한다.
     *
     * <p>채팅 메시지 상한(2,000자)을 따라가지 않는 이유는 둘이 다른 것이기 때문이다. 질문은
     * 프롬프트에 실려 모델 토큰을 쓰므로 더 짧아야 한다.
     */
    public static final int MAX_QUESTION_LENGTH = 1000;
}
