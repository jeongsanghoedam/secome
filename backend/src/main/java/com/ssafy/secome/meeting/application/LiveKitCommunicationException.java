package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/** LiveKit 경계에서 변환된 예외. retrofit·IO 예외가 이 타입 밖으로 나가지 않는다. */
public class LiveKitCommunicationException extends BusinessException {

    public LiveKitCommunicationException(String message) {
        super(ErrorCode.COMMON_500, message);
    }

    public LiveKitCommunicationException(Throwable cause) {
        super(ErrorCode.COMMON_500, cause.toString(), cause);
    }
}
