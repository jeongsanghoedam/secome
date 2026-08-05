package com.ssafy.secome.minutes.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 지워진 회의록이 있는 회의에 다시 생성을 요청했을 때 — 재생성은 같은 발화에 같은 프롬프트라
// 거의 같은 결과가 나오므로 막고, 복구를 안내한다. 프론트는 이 코드로 복구 버튼을 띄운다.
public class MeetingMinutesDeletedException extends BusinessException {

    public MeetingMinutesDeletedException(Long meetingId) {
        super(ErrorCode.MINUTES_005, "회의 " + meetingId + " 의 삭제된 회의록이 있습니다. 복구해서 사용해주세요.");
    }
}
