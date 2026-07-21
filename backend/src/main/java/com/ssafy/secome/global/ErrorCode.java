package com.ssafy.secome.global;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {

    COMMON_001(HttpStatus.BAD_REQUEST, "COMMON_001", "잘못된 요청입니다."),
    COMMON_002(HttpStatus.NOT_FOUND, "COMMON_002", "요청한 리소스를 찾을 수 없습니다."),
    MEETING_004(HttpStatus.FORBIDDEN, "MEETING_004", "해당 팀의 멤버가 아닙니다."),
    MEETING_005(HttpStatus.FORBIDDEN, "MEETING_005", "해당 회의의 참가자가 아닙니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    ErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
