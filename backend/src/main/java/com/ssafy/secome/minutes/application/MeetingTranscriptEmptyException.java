package com.ssafy.secome.minutes.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 변환이 끝난 발화가 하나도 없을 때 — 아직 변환 중이거나, 전부 실패했거나, 말이 없던 회의다.
public class MeetingTranscriptEmptyException extends BusinessException {

    public MeetingTranscriptEmptyException(Long meetingId) {
        super(ErrorCode.MINUTES_004, "회의 " + meetingId + " 의 대화 기록이 없습니다.");
    }
}
