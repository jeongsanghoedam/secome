package com.ssafy.secome.timeline.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;
import java.time.LocalDate;

/**
 * 같은 구간을 이미 다시 만드는 중일 때.
 *
 * <p>막지 않으면 더블클릭 한 번에 gpt-5 호출이 두 번 나가고, 둘이 같은 구간에 저장하며 하나가
 * 유니크 제약에 걸린다. 요청 단계에서 끊는 편이 토큰도 아끼고 응답도 정직하다.
 */
public class TimelineRegenerationInProgressException extends BusinessException {

    public TimelineRegenerationInProgressException(Long projectId, LocalDate periodStart) {
        super(ErrorCode.TIMELINE_005,
                "프로젝트 " + projectId + " 의 " + periodStart + " 주는 이미 재생성 중입니다.");
    }
}
