package com.ssafy.secome.project.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 요청자가 이 프로젝트의 리더가 아닐 때
public class NotProjectLeaderException extends BusinessException {

    public NotProjectLeaderException(Long memberId) {
        super(ErrorCode.PROJECT_001, "회원 " + memberId + " 는 이 프로젝트의 리더가 아닙니다.");
    }
}
