package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class MeetingNotOpenException extends BusinessException {

    public MeetingNotOpenException() {
        super(ErrorCode.MEETING_011);
    }
}
