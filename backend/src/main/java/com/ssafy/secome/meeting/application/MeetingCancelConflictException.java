package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 낙관적 락 충돌 — 재조회해도 취소된 상태가 아니라 원인을 알 수 없는 충돌일 때
public class MeetingCancelConflictException extends BusinessException {

    public MeetingCancelConflictException(Long meetingId) {
        super(ErrorCode.MEETING_012, "회의 " + meetingId + " 의 취소 요청이 다른 요청과 충돌했습니다.");
    }
}
