package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class MeetingFullException extends BusinessException {

    public MeetingFullException() {
        super(ErrorCode.MEETING_006);
    }
}
