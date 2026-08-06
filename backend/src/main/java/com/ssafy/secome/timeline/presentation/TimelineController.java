package com.ssafy.secome.timeline.presentation;

import com.ssafy.secome.timeline.application.TimelineService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Timeline", description = "프로젝트 연혁 API")
@RestController
@RequiredArgsConstructor
public class TimelineController {

    private final TimelineService timelineService;

    @Operation(
            summary = "프로젝트 연혁 조회",
            description = "프로젝트의 연혁 항목을 구간(그 주 월요일) 내림차순으로 반환합니다. "
                    + "각 항목은 지난 구간의 요약(ACTUAL)이거나 아직 오지 않은 구간의 제안(FORECAST)이며, "
                    + "결정·문서 변경·미결·해결·제안·채점은 body 에 JSON 객체로 담깁니다. "
                    + "links 에는 그 구간의 회의록과 바뀐 문서의 ID·제목이 담기며, FORECAST 는 null 입니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "연혁 조회 성공",
                    content = @Content(schema = @Schema(implementation = TimelineResponse.class))
            ),
            @ApiResponse(responseCode = "403", description = "TIMELINE_001: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "PROJECT_007: 해당 projectId의 프로젝트를 찾을 수 없음")
    })
    @GetMapping("/projects/{projectId}/timeline")
    public ResponseEntity<TimelineResponse> getTimeline(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId
    ) {
        return ResponseEntity.ok(TimelineResponse.from(timelineService.getTimeline(projectId, memberId)));
    }
}
