package com.ssafy.secome.meeting.domain;

public class MeetingStartTimeInPastException extends IllegalArgumentException {

    public MeetingStartTimeInPastException() {
        super("회의 시작 시각은 과거일 수 없습니다.");
    }
}
