package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class NotProjectMemberException extends BusinessException {

    public NotProjectMemberException(Long memberId) {
        super(ErrorCode.MEETING_004, "회원 " + memberId + " 는 해당 프로젝트의 멤버가 아닙니다.");
    }
}
