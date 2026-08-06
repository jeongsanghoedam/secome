package com.ssafy.secome.timeline.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 구간을 월요일이 아닌 날짜로 지정했을 때.
 *
 * <p>{@code TimelinePeriod} 는 월요일이 아니면 {@code IllegalArgumentException} 을 던지는데,
 * 그건 프로그래밍 오류를 잡는 장치라 그대로 두면 사용자 입력 하나에 500 이 나간다. 경계에서
 * 400 으로 바꾼다.
 */
public class InvalidTimelinePeriodException extends BusinessException {

    public InvalidTimelinePeriodException(String period, Throwable cause) {
        super(ErrorCode.TIMELINE_004, "구간 시작이 월요일이 아닙니다: " + period, cause);
    }
}
