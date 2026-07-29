package com.ssafy.secome.auth.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/** 쿠키는 있지만 신뢰할 수 없을 때: 서명 위조, typ 불일치, 저장행 없음, 저장된 해시와 불일치(회전/재사용). */
public class RefreshTokenInvalidException extends BusinessException {

    public RefreshTokenInvalidException() {
        super(ErrorCode.AUTH_003);
    }
}
