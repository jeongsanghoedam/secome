package com.ssafy.secome.timeline.presentation;

import com.ssafy.secome.timeline.application.TimelineRegenerationResult;
import com.ssafy.secome.timeline.domain.RegenerationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 재생성 잡 하나의 상태.
 *
 * <p>{@code COMPLETED} 를 보면 화면이 연혁을 다시 조회한다 — 만들어진 항목은 여기 실리지 않는다.
 * 같은 내용이 두 경로로 나가면 둘이 어긋났을 때 어느 쪽이 맞는지가 애매해진다.
 */
public record TimelineRegenerationStatusResponse(
        Long jobId,
        @Schema(description = "구간의 그 주 월요일", example = "2026-08-03")
        LocalDate periodStart,
        @Schema(description = "PENDING·PROCESSING 이면 아직 도는 중")
        RegenerationStatus status,
        @Schema(description = "FAILED 일 때만 채워진다")
        String failureReason,
        Instant updatedAt) {

    public static TimelineRegenerationStatusResponse from(TimelineRegenerationResult result) {
        return new TimelineRegenerationStatusResponse(
                result.jobId(), result.periodStart(), result.status(),
                result.failureReason(), result.updatedAt());
    }
}
