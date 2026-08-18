package com.ssafy.secome.timeline.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 프로젝트 멤버가 아닌 사람이 그 프로젝트의 연혁을 보거나 다시 만들려 할 때
public class NotProjectMemberException extends BusinessException {

    public NotProjectMemberException(Long projectId, Long memberId) {
        super(ErrorCode.TIMELINE_001, "회원 " + memberId + " 는 프로젝트 " + projectId + " 의 멤버가 아닙니다.");
    }
}
