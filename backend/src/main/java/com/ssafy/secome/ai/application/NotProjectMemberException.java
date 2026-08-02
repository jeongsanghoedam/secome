package com.ssafy.secome.ai.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 프로젝트 멤버가 아닌 사람이 그 프로젝트에 대해 물으려 할 때
public class NotProjectMemberException extends BusinessException {

    public NotProjectMemberException(Long projectId, Long memberId) {
        super(ErrorCode.AI_003, "회원 " + memberId + " 는 프로젝트 " + projectId + " 의 멤버가 아닙니다.");
    }
}
