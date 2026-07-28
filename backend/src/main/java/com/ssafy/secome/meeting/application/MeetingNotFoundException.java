package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class MeetingNotFoundException extends BusinessException {

    public MeetingNotFoundException() {
        super(ErrorCode.MEETING_001);
    }
}
