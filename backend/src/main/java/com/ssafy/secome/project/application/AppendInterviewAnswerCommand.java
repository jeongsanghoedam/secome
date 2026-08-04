package com.ssafy.secome.project.application;

/**
 * 이번 라운드에 노출된 질문 하나와 그 답.
 *
 * <p><b>{@code answerText} 가 비어 있는 것은 오류가 아니라 "건너뜀" 표시다.</b> 노출된 질문은
 * 답이 없어도 저장해야 AI 가 "이미 물어본 질문"임을 알고 다시 추천하지 않는다.
 */
public record AppendInterviewAnswerCommand(String questionText, String answerText) {
}
