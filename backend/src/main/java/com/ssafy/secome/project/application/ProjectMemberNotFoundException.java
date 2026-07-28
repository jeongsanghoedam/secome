package com.ssafy.secome.project.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 프로젝트에 해당 멤버가 없을 때
public class ProjectMemberNotFoundException extends BusinessException {

    public ProjectMemberNotFoundException(Long memberId) {
        super(ErrorCode.PROJECT_004, "회원 " + memberId + " 는 이 프로젝트의 멤버가 아닙니다.");
    }
}
