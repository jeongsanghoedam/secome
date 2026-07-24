package com.ssafy.secome.project.application;

// 프로젝트에 해당 멤버가 없을 때
public class ProjectMemberNotFoundException extends RuntimeException {

    public ProjectMemberNotFoundException(Long memberId) {
        super("회원 " + memberId + " 는 이 프로젝트의 멤버가 아닙니다.");
    }
}
