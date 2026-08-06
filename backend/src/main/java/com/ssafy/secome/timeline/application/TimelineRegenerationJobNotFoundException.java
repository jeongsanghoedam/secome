package com.ssafy.secome.timeline.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 없는 잡을 폴링하거나, 남의 프로젝트 잡을 물었을 때 (조회는 projectId 까지 맞아야 한다)
public class TimelineRegenerationJobNotFoundException extends BusinessException {

    public TimelineRegenerationJobNotFoundException(Long jobId) {
        super(ErrorCode.TIMELINE_006, "재생성 작업 " + jobId + " 을 찾을 수 없습니다.");
    }
}
