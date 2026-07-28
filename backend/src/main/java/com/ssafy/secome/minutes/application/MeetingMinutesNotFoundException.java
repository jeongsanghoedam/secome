package com.ssafy.secome.minutes.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 아직 AI 자동생성이 안 됐거나 존재하지 않는 meetingId일 때
public class MeetingMinutesNotFoundException extends BusinessException {

    public MeetingMinutesNotFoundException(Long meetingId) {
        super(ErrorCode.MINUTES_001, "회의 " + meetingId + " 의 회의록이 아직 생성되지 않았습니다.");
    }
}
