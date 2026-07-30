package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.ProjectTreeResult;
import com.ssafy.secome.document.application.ProjectTreeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Document", description = "아카이브 문서 API")
@RestController
@RequiredArgsConstructor
public class ProjectTreeController {

    private final ProjectTreeService projectTreeService;

    @Operation(
            summary = "문서 트리 조회",
            description = "프로젝트의 폴더와 문서를 하나의 계층 구조로 조회합니다. "
                    + "같은 깊이에서는 폴더가 먼저 나오고, 폴더에 속하지 않은 문서는 최상위에 놓입니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "트리 조회 성공",
                    content = @Content(schema = @Schema(implementation = ProjectTreeResponse.class))
            ),
            @ApiResponse(responseCode = "403", description = "DOC_004: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "PROJECT_007: 해당 projectId의 프로젝트를 찾을 수 없음")
    })
    @GetMapping("/projects/{projectId}/tree")
    public ResponseEntity<List<ProjectTreeResponse>> getProjectTree(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId
    ) {
        List<ProjectTreeResult> tree = projectTreeService.getProjectTree(projectId, memberId);
        return ResponseEntity.ok(tree.stream().map(ProjectTreeResponse::from).toList());
    }
}
