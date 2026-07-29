package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// AI 서버 경계에서 변환된 예외. RestClient 예외가 이 타입 밖으로 나가지 않는다 (ADR 0010).
public class AiServerCommunicationException extends BusinessException {

    public AiServerCommunicationException(Throwable cause) {
        super(ErrorCode.COMMON_500, cause.toString(), cause);
    }
}
