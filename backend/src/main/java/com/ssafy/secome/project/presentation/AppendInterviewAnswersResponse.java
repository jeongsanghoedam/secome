package com.ssafy.secome.project.presentation;

import io.swagger.v3.oas.annotations.media.Schema;

// 누적 개수를 돌려주면 프론트가 상한 대비 여유를 계산해 "더 조사" 버튼 노출을 결정할 수 있다.
public record AppendInterviewAnswersResponse(

        @Schema(description = "추가 후 누적 문답 수 (건너뛴 문항 포함)", example = "12")
        int totalCount
) {
}
