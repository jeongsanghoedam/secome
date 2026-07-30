package com.ssafy.secome.minutes.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 이미 회의록이 있는 회의에 다시 생성을 요청했을 때 — 이후 수정은 기존 PATCH로.
public class MeetingMinutesAlreadyExistsException extends BusinessException {

    public MeetingMinutesAlreadyExistsException(Long meetingId) {
        super(ErrorCode.MINUTES_003, "회의 " + meetingId + " 의 회의록이 이미 존재합니다.");
    }
}
