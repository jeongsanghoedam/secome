package com.ssafy.secome.project.application;

// 요청자가 이 프로젝트의 멤버가 아닐 때 (리더 여부와 무관 — 멤버이기만 하면 통과)
public class NotProjectMemberException extends RuntimeException {

    public NotProjectMemberException(Long memberId) {
        super("회원 " + memberId + " 는 이 프로젝트의 멤버가 아닙니다.");
    }
}
