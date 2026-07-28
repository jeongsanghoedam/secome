package com.ssafy.secome.project.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 이미 이 프로젝트에 속한 사람을 또 추가하려고 할 때
public class DuplicateProjectMemberException extends BusinessException {

    public DuplicateProjectMemberException(Long memberId) {
        super(ErrorCode.PROJECT_002, "회원 " + memberId + " 는 이미 이 프로젝트의 멤버입니다.");
    }
}
