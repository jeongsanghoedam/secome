package com.ssafy.secome.meeting.application;

public class MeetingNotOpenException extends RuntimeException {

    public MeetingNotOpenException() {
        super("아직 입장할 수 있는 시간이 아닙니다.");
    }
}
