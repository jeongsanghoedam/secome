package com.ssafy.secome.meeting.application;

public class MeetingNotFoundException extends RuntimeException {

    public MeetingNotFoundException() {
        super("회의를 찾을 수 없습니다.");
    }
}
