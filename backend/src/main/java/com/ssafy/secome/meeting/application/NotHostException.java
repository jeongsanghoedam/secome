package com.ssafy.secome.meeting.application;

public class NotHostException extends RuntimeException {

    public NotHostException() {
        super("권한이 부족합니다.");
    }
}
