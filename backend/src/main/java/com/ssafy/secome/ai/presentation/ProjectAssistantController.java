package com.ssafy.secome.ai.presentation;

import com.ssafy.secome.ai.application.ProjectAssistantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Project Assistant", description = "프로젝트 어시스턴트 API")
@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectAssistantController {

    private final ProjectAssistantService projectAssistantService;

    @Operation(
            summary = "어시스턴트에게 질문",
            description = """
                    프로젝트 문서를 근거로 질문에 답합니다. 답변은 마크다운이고, 출처는 별도 목록이 아니라
                    본문 안에 문서 링크로 들어 있습니다.

                    대화 맥락을 기억하지 않는 단발 질의응답입니다 — 이전 질문을 가리키는 후속 질문("아까 그거")은
                    동작하지 않습니다. 저장도 하지 않아 새로고침하면 사라집니다.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "답변 성공",
                    content = @Content(schema = @Schema(implementation = AssistantAnswerResponse.class))
            ),
            @ApiResponse(responseCode = "400", description = "COMMON_001: 질문이 비었거나 1000자를 넘음"),
            @ApiResponse(responseCode = "403", description = "AI_003: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(
                    responseCode = "429",
                    description = """
                            AI_004: AI 호출 한도 초과. **자동 재시도를 붙이면 안 됩니다** — 한도만 더 깎습니다.
                            `Retry-After` 헤더(초)만큼 기다린 뒤 사용자가 다시 시도해야 합니다.
                            """
            ),
            @ApiResponse(responseCode = "503", description = "AI_001: 답변 생성 실패. 다시 시도할 수 있음"),
            @ApiResponse(responseCode = "504", description = "AI_002: 검색이 길어져 중단. 질문을 좁혀야 함")
    })
    @PostMapping("/{projectId}/assistant/questions")
    public ResponseEntity<AssistantAnswerResponse> ask(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody AssistantQuestionRequest request
    ) {
        String answer = projectAssistantService.answer(request.toQuestion(projectId, memberId));
        return ResponseEntity.ok(new AssistantAnswerResponse(answer));
    }
}
