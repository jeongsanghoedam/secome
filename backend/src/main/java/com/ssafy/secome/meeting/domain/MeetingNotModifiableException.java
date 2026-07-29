package com.ssafy.secome.meeting.domain;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class MeetingNotModifiableException extends BusinessException {

    public MeetingNotModifiableException() {
        super(ErrorCode.MEETING_010);
    }
}
