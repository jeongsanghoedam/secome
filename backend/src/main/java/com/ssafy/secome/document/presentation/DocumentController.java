package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentService;
import com.ssafy.secome.document.dto.DocumentCreateRequest;
import com.ssafy.secome.document.dto.DocumentCreateResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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
        DocumentCreateResponse response = documentService.createDocument(projectId, memberId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
