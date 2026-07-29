package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class SessionOutOfOrderException extends BusinessException {

    public SessionOutOfOrderException() {
        super(ErrorCode.MEETING_014);
    }
}
