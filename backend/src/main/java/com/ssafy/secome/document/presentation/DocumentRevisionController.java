package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentRevisionRecommendationResult;
import com.ssafy.secome.document.application.DocumentRevisionRecommendationService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "DocumentRevision", description = "회의록 기반 문서 갱신 API")
@RestController
@RequestMapping("/projects/{projectId}/meetings/{meetingId}/document-revisions")
@RequiredArgsConstructor
public class DocumentRevisionController {

    private final DocumentRevisionRecommendationService documentRevisionRecommendationService;

    @Operation(
            summary = "갱신 대상 문서 추천",
            description = "회의록과 프로젝트 문서 제목을 근거로 갱신할 만한 문서를 추천합니다(동기, MEETING_NOTE 제외)."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "추천 목록 조회 성공 (없으면 빈 배열)",
                    content = @Content(schema = @Schema(implementation = DocumentRevisionRecommendationsResponse.class))
            ),
            @ApiResponse(responseCode = "403", description = "DOC_004: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "MINUTES_001: 회의록이 아직 생성되지 않음"),
            @ApiResponse(
                    responseCode = "429",
                    description = """
                            AI_004: AI 호출 한도 초과. **자동 재시도를 붙이면 안 됩니다** — 한도만 더 깎습니다.
                            `Retry-After` 헤더(초)만큼 기다린 뒤 사용자가 다시 시도해야 합니다.
                            """
            ),
            @ApiResponse(responseCode = "500", description = "COMMON_500: AI 서버 통신 실패")
    })
    @PostMapping("/recommendations")
    public ResponseEntity<DocumentRevisionRecommendationsResponse> recommendRevisions(
            @Parameter(description = "프로젝트 ID", required = true) @PathVariable Long projectId,
            @Parameter(description = "회의 ID", required = true) @PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId
    ) {
        List<DocumentRevisionRecommendationResult> recommendations =
                documentRevisionRecommendationService.recommend(projectId, meetingId, memberId);
        return ResponseEntity.ok(DocumentRevisionRecommendationsResponse.from(recommendations));
    }
}
