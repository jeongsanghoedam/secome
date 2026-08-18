package com.ssafy.secome.auth.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/** 쿠키는 있고 서명도 유효하지만 exp 가 지났을 때. Invalid 와 별도 코드인 이유는 로그·디버깅 구분용 */
public class RefreshTokenExpiredException extends BusinessException {

    public RefreshTokenExpiredException() {
        super(ErrorCode.AUTH_004);
    }
}
