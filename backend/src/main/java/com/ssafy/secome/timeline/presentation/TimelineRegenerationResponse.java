package com.ssafy.secome.timeline.presentation;

import io.swagger.v3.oas.annotations.media.Schema;

/** 재생성 요청을 받았다는 답. 만들어진 것은 아직 없고, 이 {@code jobId} 로 상태를 폴링한다. */
public record TimelineRegenerationResponse(
        @Schema(description = "재생성 작업 ID. 상태 폴링에 쓴다", example = "42")
        Long jobId) {
}
