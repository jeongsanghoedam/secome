package com.ssafy.secome.project.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 요청자가 이 프로젝트의 멤버가 아닐 때 (리더 여부와 무관 — 멤버이기만 하면 통과)
public class NotProjectMemberException extends BusinessException {

    public NotProjectMemberException(Long memberId) {
        super(ErrorCode.PROJECT_006, "회원 " + memberId + " 는 이 프로젝트의 멤버가 아닙니다.");
    }
}
