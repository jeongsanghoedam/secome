package com.ssafy.secome.global;

/** 어느 도메인에도 붙지 않는 일반 404. 도메인 고유 코드가 있으면 그쪽을 쓴다. */
public class NotFoundException extends BusinessException {

    public NotFoundException(String message) {
        super(ErrorCode.COMMON_004, message);
    }
}
