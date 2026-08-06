package com.ssafy.secome.timeline.application;

import com.ssafy.secome.timeline.domain.RegenerationStatus;
import com.ssafy.secome.timeline.domain.TimelineRegenerationJob;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 재생성 잡 하나의 상태. 화면이 이걸 폴링한다.
 *
 * <p>결과물은 여기 없다 — {@code COMPLETED} 를 보면 화면이 연혁을 다시 조회한다. 잡 응답에 항목을
 * 실어 보내면 같은 내용이 두 경로로 나가고, 둘이 어긋날 때 어느 쪽이 맞는지가 애매해진다.
 */
public record TimelineRegenerationResult(
        Long jobId,
        LocalDate periodStart,
        RegenerationStatus status,
        String failureReason,
        Instant updatedAt) {

    public static TimelineRegenerationResult from(TimelineRegenerationJob job) {
        return new TimelineRegenerationResult(
                job.getId(),
                job.getPeriodStart(),
                job.getStatus(),
                job.getFailureReason(),
                job.getUpdatedAt());
    }
}
