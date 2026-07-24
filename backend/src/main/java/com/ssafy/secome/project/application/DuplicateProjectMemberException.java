package com.ssafy.secome.project.application;

// 이미 이 프로젝트에 속한 사람을 또 추가하려고 할 때
public class DuplicateProjectMemberException extends RuntimeException {

    public DuplicateProjectMemberException(Long memberId) {
        super("회원 " + memberId + " 는 이미 이 프로젝트의 멤버입니다.");
    }
}
