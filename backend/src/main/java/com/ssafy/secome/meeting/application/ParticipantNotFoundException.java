package com.ssafy.secome.meeting.application;

public class ParticipantNotFoundException extends RuntimeException {

    public ParticipantNotFoundException() {
        super("대상 참가자를 찾을 수 없습니다.");
    }
}
