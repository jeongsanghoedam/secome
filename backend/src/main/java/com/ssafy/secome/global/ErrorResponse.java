package com.ssafy.secome.global;

import java.time.Instant;

public record ErrorResponse(String timestamp, int status, String code, String message, String path) {

    public static ErrorResponse of(ErrorCode errorCode, String path) {
        return new ErrorResponse(
                Instant.now().toString(),
                errorCode.getStatus().value(),
                errorCode.getCode(),
                errorCode.getMessage(),
                path
        );
    }
}
