package com.ssafy.secome.timeline.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;
import java.time.LocalDate;

/**
 * 그 구간에 회의록이 하나도 없어 요약할 근거가 없을 때.
 *
 * <p>주간 배치는 이 상황을 그냥 건너뛴다 — 회의가 없는 주는 흔하고, 그건 오류가 아니다.
 * 사람이 "이 주를 다시 만들라" 고 눌렀을 때만 이 예외로 알린다. 아무 일도 안 일어났는데
 * 성공했다고 답하면 사용자가 화면이 왜 그대로인지 알 수 없다.
 */
public class MinutesNotFoundInPeriodException extends BusinessException {

    public MinutesNotFoundInPeriodException(Long projectId, LocalDate periodStart) {
        super(ErrorCode.TIMELINE_002,
                "프로젝트 " + projectId + " 의 " + periodStart + " 주에는 회의록이 없습니다.");
    }
}
