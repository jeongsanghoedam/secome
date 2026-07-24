package com.ssafy.secome.meeting.application;

public class MeetingFullException extends RuntimeException {

    public MeetingFullException() {
        super("회의 정원이 초과되었습니다.");
    }
}
