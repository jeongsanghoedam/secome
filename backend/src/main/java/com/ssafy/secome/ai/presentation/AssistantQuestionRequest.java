package com.ssafy.secome.ai.presentation;

import com.ssafy.secome.ai.application.AssistantQuestion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistantQuestionRequest(
        @NotBlank(message = "질문은 필수 입력값입니다.")
        @Size(max = AssistantQuestion.MAX_QUESTION_LENGTH, message = "질문은 1000자를 넘을 수 없습니다.")
        String question
) {

    /**
     * {@code memberId} 를 본문이 아니라 인자로 받는 것이 이 메서드의 요점이다. 본문으로 받으면
     * 클라이언트가 남의 회원 번호를 적어 보낼 수 있고, AI 서버는 그 값을 그대로 믿는다.
     */
    public AssistantQuestion toQuestion(Long projectId, Long memberId) {
        return new AssistantQuestion(projectId, memberId, question);
    }
}
