package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class NotInvitedException extends BusinessException {

    public NotInvitedException() {
        super(ErrorCode.MEETING_005);
    }
}
