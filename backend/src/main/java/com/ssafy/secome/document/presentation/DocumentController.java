package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.application.DocumentService;
import com.ssafy.secome.document.application.DocumentTreeResult;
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
import org.springframework.web.bind.annotation.PutMapping;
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
            summary = "문서 트리 조회",
            description = "프로젝트에 속한 전체 문서의 계층 구조를 조회합니다. 최상위 문서부터 자식 문서가 재귀적으로 중첩됩니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "문서 트리 조회 성공",
                    content = @Content(schema = @Schema(implementation = DocumentTreeResponse.class))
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
    @GetMapping("/{projectId}/documents/tree")
    public ResponseEntity<List<DocumentTreeResponse>> getDocumentTree(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId
    ) {
        List<DocumentTreeResult> tree = documentService.getDocumentTree(projectId, memberId);
        return ResponseEntity.ok(tree.stream().map(DocumentTreeResponse::from).toList());
    }

    @Operation(
            summary = "문서 수정",
            description = "아카이브 문서의 카테고리·제목·내용을 수정합니다. 작성자 본인만 수정할 수 있습니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "문서 수정 성공",
                    content = @Content(schema = @Schema(implementation = DocumentUpdateResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "COMMON_001: 필수 입력값(category, title, content) 누락 / DOC_003: 존재하지 않는 카테고리"
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "DOC_002: 작성자가 아니어서 수정할 권한이 없음 / DOC_004: 해당 프로젝트의 멤버가 아님"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "COMMON_004: 해당 projectId의 프로젝트를 찾을 수 없음 / DOC_001: 해당 문서를 찾을 수 없음"
            )
    })
    @PutMapping("/{projectId}/documents/{id}")
    public ResponseEntity<DocumentUpdateResponse> updateDocument(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @Parameter(description = "문서 ID", required = true)
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody DocumentUpdateRequest request
    ) {
        DocumentResult document = documentService.updateDocument(projectId, id, memberId, request.toCommand());
        return ResponseEntity.ok(DocumentUpdateResponse.from(document));
    }
}

