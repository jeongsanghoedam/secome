package com.ssafy.secome.ai.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 지금은 변환하지 못했다. <b>다시 하면 될 수도 있다.</b>
 *
 * <p>모델 제공자 장애, 서명 주소 만료, 네트워크 문제, 타임아웃이 여기 해당한다. 부르는 쪽은
 * 상한을 두고 다시 시도한다.
 */
public class TranscriptionTemporarilyUnavailableException extends BusinessException {

    public TranscriptionTemporarilyUnavailableException(String message, Throwable cause) {
        super(ErrorCode.COMMON_500, message, cause);
    }
}
