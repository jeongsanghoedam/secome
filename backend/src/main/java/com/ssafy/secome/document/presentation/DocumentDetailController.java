package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentDetailResult;
import com.ssafy.secome.document.application.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Document", description = "아카이브 문서 API")
@RestController
@RequestMapping("/documents")
@RequiredArgsConstructor
public class DocumentDetailController {

    private final DocumentService documentService;

    @Operation(
            summary = "문서 상세 조회",
            description = "문서 ID만으로 본문과 폴더 경로를 포함한 상세 내용을 조회합니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "문서 상세 조회 성공",
                    content = @Content(schema = @Schema(implementation = DocumentDetailResponse.class))
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "DOC_004: 해당 프로젝트의 멤버가 아님"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "DOC_001: 해당 문서를 찾을 수 없음"
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<DocumentDetailResponse> getDocument(
            @Parameter(description = "문서 ID", required = true)
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Long memberId
    ) {
        DocumentDetailResult detail = documentService.getDocumentDetail(id, memberId);
        return ResponseEntity.ok(DocumentDetailResponse.from(detail));
    }
}
