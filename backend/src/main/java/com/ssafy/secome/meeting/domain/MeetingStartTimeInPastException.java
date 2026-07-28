package com.ssafy.secome.meeting.domain;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class MeetingStartTimeInPastException extends BusinessException {

    public MeetingStartTimeInPastException() {
        super(ErrorCode.MEETING_009);
    }
}
