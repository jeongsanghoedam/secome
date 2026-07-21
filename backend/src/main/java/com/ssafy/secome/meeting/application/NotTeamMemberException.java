package com.ssafy.secome.meeting.application;

public class NotTeamMemberException extends RuntimeException {

    public NotTeamMemberException(Long memberId) {
        super("회원 " + memberId + " 는 해당 팀의 멤버가 아닙니다.");
    }
}
