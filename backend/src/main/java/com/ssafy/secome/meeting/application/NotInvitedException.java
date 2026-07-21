package com.ssafy.secome.meeting.application;

public class NotInvitedException extends RuntimeException {

    public NotInvitedException() {
        super("초대받지 않은 회의입니다.");
    }
}
