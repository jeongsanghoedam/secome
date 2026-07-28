package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 초대 목록에 호스트밖에 없어 참가자가 한 명도 남지 않을 때
public class ParticipantRequiredException extends BusinessException {

    public ParticipantRequiredException() {
        super(ErrorCode.COMMON_001, "호스트 외 참가자가 최소 1명 필요합니다.");
    }
}
