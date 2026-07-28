package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class NotMeetingParticipantException extends BusinessException {

    public NotMeetingParticipantException(Long memberId) {
        super(ErrorCode.MEETING_005, "회원 " + memberId + " 는 해당 회의의 참가자가 아닙니다.");
    }
}
