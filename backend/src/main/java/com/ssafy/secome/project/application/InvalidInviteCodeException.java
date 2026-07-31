package com.ssafy.secome.project.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 그런 초대 코드를 가진 프로젝트가 없을 때 (오타든 무효화된 옛 코드든 구분 없이 404)
public class InvalidInviteCodeException extends BusinessException {

    public InvalidInviteCodeException(String inviteCode) {
        super(ErrorCode.PROJECT_008, "초대 코드 " + inviteCode + " 에 해당하는 프로젝트가 없습니다.");
    }
}
