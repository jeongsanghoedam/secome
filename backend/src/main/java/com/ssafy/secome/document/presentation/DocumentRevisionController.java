package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentRevisionJobService;
import com.ssafy.secome.document.application.DocumentRevisionPollingService;
import com.ssafy.secome.document.application.DocumentRevisionRecommendationResult;
import com.ssafy.secome.document.application.DocumentRevisionRecommendationService;
import com.ssafy.secome.document.application.DocumentRevisionSuggestionResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "DocumentRevision", description = "회의록 기반 문서 갱신 API")
@RestController
@RequestMapping("/projects/{projectId}/meetings/{meetingId}/document-revisions")
@RequiredArgsConstructor
public class DocumentRevisionController {

    private final DocumentRevisionRecommendationService documentRevisionRecommendationService;
    private final DocumentRevisionJobService documentRevisionJobService;
    private final DocumentRevisionPollingService documentRevisionPollingService;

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

    @Operation(
            summary = "갱신 잡 생성",
            description = "선택한 문서들의 갱신 잡을 비동기로 시작합니다. 문서마다 PENDING 제안을 만들고 즉시 응답한다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "202",
                    description = "잡 생성 성공, 결과는 GET으로 폴링",
                    content = @Content(schema = @Schema(implementation = DocumentRevisionJobResponse.class))
            ),
            @ApiResponse(responseCode = "400", description = "COMMON_001: documentIds 누락/빈 배열"),
            @ApiResponse(responseCode = "403", description = "DOC_004: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "MINUTES_001: 회의록 없음 / DOC_001: 문서 없음·다른 프로젝트·MEETING_NOTE"),
            @ApiResponse(responseCode = "409", description = "REVISION_001: 이미 진행 중인 갱신 잡이 있음")
    })
    @PostMapping
    public ResponseEntity<DocumentRevisionJobResponse> createJob(
            @Parameter(description = "프로젝트 ID", required = true) @PathVariable Long projectId,
            @Parameter(description = "회의 ID", required = true) @PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody DocumentRevisionJobCreateRequest request
    ) {
        List<Long> suggestionIds =
                documentRevisionJobService.createJob(projectId, meetingId, memberId, request.toCommand());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(DocumentRevisionJobResponse.from(suggestionIds));
    }

    @Operation(
            summary = "갱신 잡 상태 폴링",
            description = "이 회의의 최신 갱신 잡에 속한 제안 목록을 조회합니다. "
                    + "PENDING/PROCESSING인 제안은 본문 필드가 null입니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "조회 성공 (잡이 없으면 빈 배열)",
                    content = @Content(schema = @Schema(implementation = DocumentRevisionSuggestionsResponse.class))
            ),
            @ApiResponse(responseCode = "403", description = "DOC_004: 해당 프로젝트의 멤버가 아님")
    })
    @GetMapping
    public ResponseEntity<DocumentRevisionSuggestionsResponse> getSuggestions(
            @Parameter(description = "프로젝트 ID", required = true) @PathVariable Long projectId,
            @Parameter(description = "회의 ID", required = true) @PathVariable Long meetingId,
            @AuthenticationPrincipal Long memberId
    ) {
        List<DocumentRevisionSuggestionResult> suggestions =
                documentRevisionPollingService.getSuggestions(projectId, meetingId, memberId);
        return ResponseEntity.ok(DocumentRevisionSuggestionsResponse.from(suggestions));
    }
}
