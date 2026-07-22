package com.ssafy.secome.global.error;

import lombok.Getter;

@Getter
public enum ErrorCode {

    COMMON_001(400, "필수 입력값이 누락되었습니다."),
    DOC_003(400, "존재하지 않는 카테고리입니다."),
    COMMON_004(404, "해당 projectId의 프로젝트를 찾을 수 없습니다.");

    private final int status;
    private final String message;

    ErrorCode(int status, String message) {
        this.status = status;
        this.message = message;
    }
}
