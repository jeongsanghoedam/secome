package com.ssafy.secome.timeline.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;
import java.time.LocalDate;

/**
 * 같은 구간의 항목을 두 요청이 동시에 만들었을 때.
 *
 * <p>존재 확인과 저장 사이에 AI 호출이 20초~2분 들어가고 그 구간은 트랜잭션 밖이라, 주간 배치와
 * 사람의 재생성 요청이 겹치면 둘 다 "없음" 을 읽고 나중 것이 유니크 제약
 * ({@code uk_project_timeline_entry}) 에 걸린다. 그 창이 2분이라 좁지 않다.
 *
 * <p>{@code DataIntegrityViolationException} 을 그대로 흘리면 500 이 나가므로 여기서 409 로
 * 통일한다 — {@code MeetingMinutesGenerationService} 가 같은 모양(존재 확인 → 긴 AI 호출 →
 * 저장)에서 쓰는 처리와 같다.
 */
public class TimelineEntryAlreadyExistsException extends BusinessException {

    public TimelineEntryAlreadyExistsException(Long projectId, LocalDate periodStart, Throwable cause) {
        super(ErrorCode.TIMELINE_003,
                "프로젝트 " + projectId + " 의 " + periodStart + " 주 항목이 이미 만들어져 있습니다.",
                cause);
    }
}
