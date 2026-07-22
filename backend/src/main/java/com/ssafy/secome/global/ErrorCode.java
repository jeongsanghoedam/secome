package com.ssafy.secome.global;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {

    COMMON_001(HttpStatus.BAD_REQUEST, "COMMON_001", "잘못된 요청입니다."),
    COMMON_002(HttpStatus.NOT_FOUND, "COMMON_002", "요청한 리소스를 찾을 수 없습니다."),
    COMMON_500(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_500", "서버 오류가 발생했습니다."),
    MEETING_001(HttpStatus.NOT_FOUND, "MEETING_001", "회의를 찾을 수 없습니다."),
    MEETING_004(HttpStatus.FORBIDDEN, "MEETING_004", "해당 팀의 멤버가 아닙니다."),
    MEETING_005(HttpStatus.FORBIDDEN, "MEETING_005",  "초대받지 않은 회의입니다."),
    MEETING_006(HttpStatus.CONFLICT, "MEETING_006", "회의 정원이 초과되었습니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    ErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
