package com.ssafy.secome.meeting.application;

public class NotMeetingParticipantException extends RuntimeException {

    public NotMeetingParticipantException(Long memberId) {
        super("회원 " + memberId + " 는 해당 회의의 참가자가 아닙니다.");
    }
}
