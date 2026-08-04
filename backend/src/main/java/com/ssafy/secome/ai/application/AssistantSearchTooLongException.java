package com.ssafy.secome.ai.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 답을 찾다가 제풀에 지쳤다. <b>같은 질문을 다시 물어도 같다.</b>
 *
 * <p>어시스턴트가 자료를 뒤지는 횟수 상한에 걸린 경우다(504). 재시도가 아니라 질문을 좁히는 것이
 * 해법이라, 이 갈래를 따로 두어야 사용자에게 그렇게 안내할 수 있다.
 */
public class AssistantSearchTooLongException extends BusinessException {

    public AssistantSearchTooLongException(String message, Throwable cause) {
        super(ErrorCode.AI_002, message, cause);
    }
}
