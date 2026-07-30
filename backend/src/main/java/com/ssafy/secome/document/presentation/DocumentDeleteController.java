package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Document", description = "아카이브 문서 API")
@RestController
@RequestMapping("/documents")
@RequiredArgsConstructor
public class DocumentDeleteController {

    private final DocumentService documentService;

    @Operation(
            summary = "문서 삭제",
            description = "문서를 영구적으로 삭제합니다. 작성자 본인 또는 해당 프로젝트의 리더만 삭제할 수 있습니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "문서 삭제 성공"),
            @ApiResponse(responseCode = "403", description = "DOC_002: 작성자도 리더도 아님 / DOC_004: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "DOC_001: 해당 문서를 찾을 수 없음"),
            @ApiResponse(responseCode = "409", description = "DOC_005: 회의 참고 문서로 등록되어 있어 삭제할 수 없음")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocument(
            @Parameter(description = "문서 ID", required = true)
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Long memberId
    ) {
        documentService.deleteDocument(id, memberId);
        return ResponseEntity.noContent().build();
    }
}
