package com.ssafy.secome.notification.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * Jackson 경계에서 변환된 예외. Payload 는 String 3개짜리 record 라 실제로는 도달할 수 없고,
 * 도달했다면 직렬화 설정이 깨진 버그다 — 조용히 넘기지 않는다.
 */
public class PushPayloadSerializationException extends BusinessException {

    public PushPayloadSerializationException(String title, Throwable cause) {
        super(ErrorCode.COMMON_500, "알림 페이로드 직렬화 실패: title=" + title, cause);
    }
}
