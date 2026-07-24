package com.ssafy.secome.meeting.domain;

public class MeetingNotModifiableException extends IllegalStateException {

    public MeetingNotModifiableException() {
        super("예약 상태의 회의만 변경할 수 있습니다.");
    }
}
