package com.ssafy.secome.ai.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 짧은 시간에 AI 를 너무 자주 불렀다. <b>다시 물어도 지금은 같다</b> — 윈도가 넘어가야 풀린다.
 *
 * <p>{@link AssistantUnavailableException}(503) 과 갈라놓아야 한다. 저쪽은 "우리가 실패했으니
 * 다시 시도해도 된다" 이고 이쪽은 "당신이 너무 많이 불렀으니 기다려야 한다" 다. 프론트가 자동
 * 재시도를 붙일 수 있는 쪽은 저쪽뿐이다 — 이 응답에 재시도를 걸면 한도만 더 깎는다.
 *
 * <p>메시지에 회원 번호를 담지만 {@code GlobalExceptionHandler} 는 4xx 에서 예외 메시지를 찍지
 * 않는다. 누가 걸렸는지 보려면 던지는 자리에서 남겨야 한다.
 */
public class AiCallRateExceededException extends BusinessException {

    public AiCallRateExceededException(Long memberId) {
        super(ErrorCode.AI_004, "회원 " + memberId + " 가 AI 호출 한도를 넘었습니다.");
    }
}
