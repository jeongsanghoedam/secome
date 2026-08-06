package com.ssafy.secome.timeline.presentation;

import com.ssafy.secome.timeline.application.TimelineRegenerationJobService;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Timeline", description = "프로젝트 연혁 API")
@RestController
@RequiredArgsConstructor
public class TimelineController {

    private final TimelineService timelineService;
    private final TimelineRegenerationJobService timelineRegenerationJobService;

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

    @Operation(
            summary = "구간 재생성 요청",
            description = "그 구간의 요약을 다시 만듭니다. AI 호출이 20초~2분 걸려 여기서 기다리지 않고 "
                    + "202 와 jobId 를 먼저 돌려줍니다. 진행 상태는 아래 폴링 API 로 확인하고, "
                    + "COMPLETED 를 보면 연혁 조회를 다시 하면 됩니다. 그 구간이 이미 재생성 중이면 "
                    + "거절하지 않고 **도는 중인 jobId 를 그대로** 돌려줍니다 — AI 는 한 번만 호출됩니다.\n\n"
                    + "이미 도래한 구간의 제안(FORECAST)은 채점의 기준선이라 이 요청으로도 바뀌지 않습니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "재생성 큐에 들어감",
                    content = @Content(schema = @Schema(implementation = TimelineRegenerationResponse.class))),
            @ApiResponse(responseCode = "400", description = "TIMELINE_004: week 가 그 주 월요일이 아님"),
            @ApiResponse(responseCode = "403", description = "TIMELINE_001: 해당 프로젝트의 멤버가 아님")
    })
    @PostMapping("/projects/{projectId}/timeline/{week}/regenerate")
    public ResponseEntity<TimelineRegenerationResponse> regenerate(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @Parameter(description = "구간의 그 주 월요일 (YYYY-MM-DD)", required = true, example = "2026-08-03")
            @PathVariable("week") String week,
            @AuthenticationPrincipal Long memberId
    ) {
        Long jobId = timelineRegenerationJobService.request(projectId, week, memberId);
        return ResponseEntity.accepted().body(new TimelineRegenerationResponse(jobId));
    }

    @Operation(
            summary = "재생성 진행 상태 조회",
            description = "PENDING·PROCESSING 이면 아직 도는 중입니다. COMPLETED 를 보면 연혁을 다시 조회하고, "
                    + "FAILED 면 failureReason 을 보여주면 됩니다. 만들어진 항목은 이 응답에 실리지 않습니다 — "
                    + "같은 내용이 두 경로로 나가면 어긋났을 때 어느 쪽이 맞는지가 애매해집니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공",
                    content = @Content(schema = @Schema(implementation = TimelineRegenerationStatusResponse.class))),
            @ApiResponse(responseCode = "403", description = "TIMELINE_001: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "TIMELINE_006: 해당 재생성 작업을 찾을 수 없음")
    })
    @GetMapping("/projects/{projectId}/timeline/regenerations/{jobId}")
    public ResponseEntity<TimelineRegenerationStatusResponse> getRegeneration(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @Parameter(description = "재생성 작업 ID", required = true)
            @PathVariable("jobId") Long jobId,
            @AuthenticationPrincipal Long memberId
    ) {
        return ResponseEntity.ok(TimelineRegenerationStatusResponse.from(
                timelineRegenerationJobService.get(projectId, jobId, memberId)));
    }
}
