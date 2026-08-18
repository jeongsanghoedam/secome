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

    @Operation(
            summary = "AI 문서 초안 생성",
            description = """
                    서류 한 건의 초안을 AI 가 쓰고, 변환해 문서로 저장합니다. **여러 건을 만들 땐 이 API 를
                    서류마다 한 번씩 호출**하세요 — 한 요청에 여러 서류를 담으면 뒤쪽이 껍데기가 됩니다.

                    **동시 호출은 5건까지**로 제한해 주세요. 한 건이 실패해도 나머지와 독립이라 실패한
                    건만 다시 부르면 됩니다. 응답까지 수십 초 걸리니 로딩 UI 가 필요합니다.

                    `siblingTitles` 에는 이번에 만드는 전체 제목을 모든 호출에 똑같이 넣습니다
                    (자기 자신이 들어 있어도 됩니다). 내용이 겹치지 않게 하는 데 쓰입니다.

                    **응답의 `title` 은 요청과 다를 수 있습니다** — 아는 서류면 AI 가 표준 표기로
                    고칩니다("프로젝트기획서" → "프로젝트 기획서"). 화면 표시는 응답 값을 쓰세요.
                    초안은 폴더를 지정하지 않아 루트에 만들어집니다.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "초안 생성·저장 성공",
                    content = @Content(schema = @Schema(implementation = AiDraftResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "COMMON_001: title 누락·300자 초과, description 300자 초과, "
                            + "siblingTitles 30건 초과 또는 원소가 비어 있음·300자 초과"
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
                    description = "COMMON_500: AI 서버 호출 실패, 또는 AI 가 제목만 돌려줘 저장할 본문이 없음"
            )
    })
    @PostMapping("/{projectId}/documents/ai-drafts")
    public ResponseEntity<AiDraftResponse> createAiDraft(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody AiDraftRequest request
    ) {
        DocumentResult document = documentDraftService.createDraft(projectId, memberId, request.toSpec());
        return ResponseEntity.status(HttpStatus.CREATED).body(AiDraftResponse.from(document));
    }
}
