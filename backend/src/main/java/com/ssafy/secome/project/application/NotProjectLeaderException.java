package com.ssafy.secome.project.application;

// 요청자가 이 프로젝트의 리더가 아닐 때
public class NotProjectLeaderException extends RuntimeException {

    public NotProjectLeaderException(Long memberId) {
        super("회원 " + memberId + " 는 이 프로젝트의 리더가 아닙니다.");
    }
}
