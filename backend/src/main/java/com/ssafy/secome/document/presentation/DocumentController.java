package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentDraftService;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.application.DocumentService;
import com.ssafy.secome.document.domain.DocumentCategory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Document", description = "아카이브 문서 API")
@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;
    private final DocumentDraftService documentDraftService;

    @Operation(
            summary = "문서 생성",
            description = "특정 프로젝트에 새로운 아카이브 문서를 생성(저장)합니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "문서 생성 성공",
                    content = @Content(schema = @Schema(implementation = DocumentCreateResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "COMMON_001: 필수 입력값(title, content) 누락 / DOC_003: 존재하지 않는 카테고리"
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "DOC_004: 해당 프로젝트의 멤버가 아님"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "COMMON_004: 해당 projectId의 프로젝트를 찾을 수 없음"
            )
    })
    @PostMapping("/{projectId}/documents")
    public ResponseEntity<DocumentCreateResponse> createDocument(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody DocumentCreateRequest request
    ) {
        DocumentResult document = documentService.createDocument(projectId, memberId, request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(DocumentCreateResponse.from(document));
    }

    @Operation(
            summary = "문서 목록 조회",
            description = "특정 프로젝트의 아카이브 문서 목록을 최신순으로 조회합니다. category 파라미터를 생략하면 전체 카테고리를 조회합니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "문서 목록 조회 성공",
                    content = @Content(schema = @Schema(implementation = DocumentListResponse.class))
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "DOC_004: 해당 프로젝트의 멤버가 아님"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "COMMON_004: 해당 projectId의 프로젝트를 찾을 수 없음"
            )
    })
    @GetMapping("/{projectId}/documents")
    public ResponseEntity<List<DocumentListResponse>> getDocuments(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId,
            @Parameter(description = "카테고리 필터 (생략 시 전체 조회)", schema = @Schema(implementation = DocumentCategory.class))
            @RequestParam(value = "category", required = false) DocumentCategory category
    ) {
        List<DocumentResult> documents = documentService.getDocuments(projectId, memberId, category);
        return ResponseEntity.ok(documents.stream().map(DocumentListResponse::from).toList());
    }

    @Operation(
            summary = "문서 템플릿 추천",
            description = """
                    프로젝트 이름·설명과 인터뷰 문답을 근거로 만들면 좋을 서류를 AI 가 추천합니다. 요청 본문은 없습니다.

                    **응답까지 36~62초 걸립니다.** 로딩 UI 가 필요하고, 자동 재시도는 하지 마세요(사용자 액션으로만).
                    두 목록이 모두 빈 200 도 정상 응답이니 "추천 없음 — 직접 입력으로 진행"으로 처리하세요.

                    저장하는 것이 없어 여러 번 불러도 남는 흔적이 없습니다. 200 인 것도 그래서입니다.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "추천 성공 (빈 목록 포함)",
                    content = @Content(schema = @Schema(implementation = TemplateRecommendationsResponse.class))
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "DOC_004: 해당 프로젝트의 멤버가 아님"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "PROJECT_007: 해당 projectId의 프로젝트를 찾을 수 없음"
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "COMMON_500: AI 서버 호출 실패(연결·타임아웃·5xx)"
            )
    })
    @PostMapping("/{projectId}/documents/template-recommendations")
    public ResponseEntity<TemplateRecommendationsResponse> recommendTemplates(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId
    ) {
        // 저장하지 않으니 201 이 아니라 200 이다. 그럼에도 POST 인 것은 비싸고(수십 초·LLM 과금)
        // 멱등하지 않은 계산이라, GET 으로 두면 캐싱·중복 프리페치가 오히려 해롭기 때문이다.
        return ResponseEntity.ok(
                TemplateRecommendationsResponse.from(documentDraftService.recommendTemplates(projectId, memberId)));
    }
}
