package com.ssafy.secome.meeting.domain;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class SessionNotModifiableException extends BusinessException {

    public SessionNotModifiableException() {
        super(ErrorCode.MEETING_014);
    }
}
