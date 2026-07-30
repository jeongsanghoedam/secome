package com.ssafy.secome.auth.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/** 요청에 refresh 쿠키 자체가 없을 때. */
public class RefreshTokenMissingException extends BusinessException {

    public RefreshTokenMissingException() {
        super(ErrorCode.AUTH_002);
    }
}
