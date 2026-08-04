package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class SessionNotInMeetingException extends BusinessException {

    public SessionNotInMeetingException(Long sessionId, Long meetingId) {
        super(ErrorCode.MEETING_002, "안건 " + sessionId + " 는 회의 " + meetingId + " 에 속하지 않습니다.");
    }
}
