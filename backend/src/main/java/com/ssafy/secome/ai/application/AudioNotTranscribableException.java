package com.ssafy.secome.ai.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 이 오디오는 변환할 수 없다. <b>다시 불러도 같은 결과다.</b>
 *
 * <p>파일이 모델의 크기 상한을 넘거나, 컨테이너 형식을 알 수 없는 경우다. 부르는 쪽은 재시도하지
 * 말고 그 자리에서 실패로 확정해야 한다 — 구분하지 않으면 같은 파일을 상한까지 내려받아 올리며
 * 시간과 호출비만 쓴다.
 */
public class AudioNotTranscribableException extends BusinessException {

    public AudioNotTranscribableException(String message, Throwable cause) {
        super(ErrorCode.COMMON_001, message, cause);
    }
}
