package com.ssafy.secome.meeting.application;

public class NotProjectMemberException extends RuntimeException {

    public NotProjectMemberException(Long memberId) {
        super("회원 " + memberId + " 는 해당 프로젝트의 멤버가 아닙니다.");
    }
}
