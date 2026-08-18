package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class NotHostException extends BusinessException {

    public NotHostException() {
        super(ErrorCode.AUTH_005);
    }
}
