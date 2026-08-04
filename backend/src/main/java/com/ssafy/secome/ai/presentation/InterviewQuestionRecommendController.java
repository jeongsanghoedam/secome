package com.ssafy.secome.ai.presentation;

import com.ssafy.secome.ai.application.InterviewQuestionRecommendService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// URL 은 /projects/... 지만 컨트롤러는 기능을 소유한 ai 에 둔다 — ProjectAssistantController 선례.
@Tag(name = "Interview Question Recommendation", description = "인터뷰 추천 질문 API")
@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class InterviewQuestionRecommendController {

    private final InterviewQuestionRecommendService interviewQuestionRecommendService;

    @Operation(
            summary = "인터뷰 추천 질문 조회",
            description = """
                    지금까지의 문답을 근거로 더 물으면 좋을 질문을 AI 가 만들어 줍니다. 요청 본문은 없습니다.

                    **빈 `questions` 는 정상 응답입니다** — "더 물을 것 없음"이라는 뜻이니 다음 단계로 보내세요.
                    가벼운 모델이라 수 초 수준이지만 로딩 표시는 필요합니다.

                    `totalCount`/`maxCount` 로 남은 여유를 계산할 수 있습니다. **`maxCount` 를 하드코딩하지 마세요.**
                    반환되는 질문 수는 남은 슬롯 이내로 서버가 잘라 줍니다 — 노출된 질문은 답이 없어도 전부
                    저장되기 때문입니다.

                    저장하는 것이 없어 여러 번 불러도 남는 흔적이 없습니다. 200 인 것도 그래서입니다.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "추천 성공 (빈 목록 포함)",
                    content = @Content(schema = @Schema(implementation = InterviewQuestionRecommendationsResponse.class))
            ),
            @ApiResponse(responseCode = "403", description = "AI_003: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "PROJECT_007: 해당 projectId의 프로젝트를 찾을 수 없음"),
            @ApiResponse(responseCode = "500", description = "COMMON_500: AI 서버 호출 실패(연결·타임아웃·non-2xx)")
    })
    @PostMapping("/{projectId}/interview-question-recommendations")
    public ResponseEntity<InterviewQuestionRecommendationsResponse> recommendQuestions(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId
    ) {
        // 저장하지 않으니 200 이다. 그럼에도 POST 인 것은 LLM 과금이 붙는 비멱등 계산이라,
        // GET 으로 두면 캐싱·중복 프리페치가 오히려 해롭기 때문이다 (템플릿 추천과 같은 이유).
        return ResponseEntity.ok(InterviewQuestionRecommendationsResponse.from(
                interviewQuestionRecommendService.recommendQuestions(projectId, memberId)));
    }
}
