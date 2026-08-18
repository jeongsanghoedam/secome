package com.ssafy.secome.graph.presentation;

import com.ssafy.secome.graph.application.GraphResult;
import com.ssafy.secome.graph.application.GraphService;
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

@Tag(name = "Graph", description = "프로젝트 지식 그래프 API")
@RestController
@RequiredArgsConstructor
public class GraphController {

    private final GraphService graphService;

    @Operation(
            summary = "지식 그래프 조회",
            description = "프로젝트의 폴더·문서·회의록을 노드로, 폴더 소속(HIERARCHY)·문서 참조(REFERENCE)"
                    + "·회의 참조(MEETING_REF)·키워드 유사도(KEYWORD)를 엣지로 반환합니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "그래프 조회 성공",
                    content = @Content(schema = @Schema(implementation = GraphResult.class))
            ),
            @ApiResponse(responseCode = "403", description = "GRAPH_001: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "PROJECT_007: 해당 projectId의 프로젝트를 찾을 수 없음")
    })
    @GetMapping("/projects/{projectId}/graph")
    public ResponseEntity<GraphResult> getGraph(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId
    ) {
        return ResponseEntity.ok(graphService.getGraph(projectId, memberId));
    }
}
