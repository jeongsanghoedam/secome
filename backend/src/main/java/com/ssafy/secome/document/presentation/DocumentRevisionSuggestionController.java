package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentRevisionApplyService;
import com.ssafy.secome.document.application.DocumentRevisionRejectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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

// document-revisions/{suggestionId}로 시작하되 meetingId가 경로에 없어(DocumentRevisionController와
// 프리픽스가 다름) DocumentDetailController처럼 별도 컨트롤러로 둔다.
@Tag(name = "DocumentRevision", description = "회의록 기반 문서 갱신 API")
@RestController
@RequestMapping("/projects/{projectId}/document-revisions/{suggestionId}")
@RequiredArgsConstructor
public class DocumentRevisionSuggestionController {

    private final DocumentRevisionApplyService documentRevisionApplyService;
    private final DocumentRevisionRejectService documentRevisionRejectService;

    @Operation(
            summary = "제안 적용",
            description = "완료된 갱신 제안을 승인해 문서 본문에 반영합니다. "
                    + "문서 작성자가 아니어도 프로젝트 멤버면 누구나 적용할 수 있습니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "적용 성공"),
            @ApiResponse(responseCode = "403", description = "DOC_004: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404",
                    description = "REVISION_004: 제안을 찾을 수 없음 / DOC_001: 문서를 찾을 수 없음"),
            @ApiResponse(responseCode = "409",
                    description = "REVISION_002: 완료되지 않았거나 이미 처리됨 / "
                            + "REVISION_003: 검토하는 사이 문서가 편집됨")
    })
    @PostMapping("/apply")
    public ResponseEntity<Void> apply(
            @Parameter(description = "프로젝트 ID", required = true) @PathVariable Long projectId,
            @Parameter(description = "제안 ID", required = true) @PathVariable Long suggestionId,
            @AuthenticationPrincipal Long memberId
    ) {
        documentRevisionApplyService.apply(projectId, suggestionId, memberId);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "제안 거절",
            description = "완료된 갱신 제안을 거절합니다. 문서는 손대지 않습니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "거절 성공"),
            @ApiResponse(responseCode = "403", description = "DOC_004: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "REVISION_004: 제안을 찾을 수 없음"),
            @ApiResponse(responseCode = "409", description = "REVISION_002: 완료되지 않았거나 이미 처리됨")
    })
    @PostMapping("/reject")
    public ResponseEntity<Void> reject(
            @Parameter(description = "프로젝트 ID", required = true) @PathVariable Long projectId,
            @Parameter(description = "제안 ID", required = true) @PathVariable Long suggestionId,
            @AuthenticationPrincipal Long memberId
    ) {
        documentRevisionRejectService.reject(projectId, suggestionId, memberId);
        return ResponseEntity.ok().build();
    }
}
