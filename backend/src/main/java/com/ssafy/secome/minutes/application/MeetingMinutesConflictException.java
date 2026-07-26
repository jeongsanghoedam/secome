package com.ssafy.secome.minutes.application;

// 낙관적 락 충돌 — 내가 읽은 사이 다른 요청이 먼저 저장했을 때
public class MeetingMinutesConflictException extends RuntimeException {

    public MeetingMinutesConflictException(Long meetingId) {
        super("회의 " + meetingId + " 의 회의록이 다른 요청에 의해 먼저 수정되었습니다.");
    }
}
