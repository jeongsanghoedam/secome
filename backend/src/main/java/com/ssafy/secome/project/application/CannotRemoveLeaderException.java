package com.ssafy.secome.project.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 리더는 제거(탈퇴)될 수 없을 때
public class CannotRemoveLeaderException extends BusinessException {

    public CannotRemoveLeaderException(Long memberId) {
        super(ErrorCode.PROJECT_005, "회원 " + memberId + " 는 이 프로젝트의 리더라 제거할 수 없습니다.");
    }
}
