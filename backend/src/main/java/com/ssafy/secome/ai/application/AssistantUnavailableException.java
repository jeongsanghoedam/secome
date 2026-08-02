package com.ssafy.secome.ai.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 지금은 답을 만들지 못했다. <b>다시 물으면 될 수도 있다.</b>
 *
 * <p>AI 서버가 LLM 호출에 실패했거나(502), 연결이 안 되거나, 제한 시간 안에 응답이 오지 않은
 * 경우다. 사용자에게는 "잠시 후 다시" 를 안내한다.
 */
public class AssistantUnavailableException extends BusinessException {

    public AssistantUnavailableException(String message, Throwable cause) {
        super(ErrorCode.AI_001, message, cause);
    }

    /** 응답이 비어 있을 때처럼 감쌀 예외가 없는 경우. */
    public AssistantUnavailableException(String message) {
        super(ErrorCode.AI_001, message);
    }
}
