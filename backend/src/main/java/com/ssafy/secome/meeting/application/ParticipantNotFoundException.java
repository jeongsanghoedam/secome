package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class ParticipantNotFoundException extends BusinessException {

    public ParticipantNotFoundException() {
        super(ErrorCode.MEETING_007);
    }
}
