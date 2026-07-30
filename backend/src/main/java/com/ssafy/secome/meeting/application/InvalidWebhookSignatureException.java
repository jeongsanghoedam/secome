package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 녹음 완료 소식의 서명이 맞지 않는다. 이 경로는 사용자 인증을 거치지 않으므로 서명 검증이
 * 유일한 방어선이다.
 */
public class InvalidWebhookSignatureException extends BusinessException {

    public InvalidWebhookSignatureException(String message) {
        super(ErrorCode.MEETING_013, message);
    }

    public InvalidWebhookSignatureException(Throwable cause) {
        super(ErrorCode.MEETING_013, "녹음 웹훅을 신뢰할 수 없습니다.", cause);
    }
}
