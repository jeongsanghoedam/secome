package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentDetailResult;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.application.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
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

    @Operation(
            summary = "문서 이동",
            description = "문서를 다른 폴더로 옮깁니다. folderId 를 null 로 보내면 폴더에서 꺼내 최상위로 올립니다. "
                    + "문서는 자식을 갖지 않으므로 따라 움직이는 것이 없습니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "문서 이동 성공",
                    content = @Content(schema = @Schema(implementation = DocumentMoveResponse.class))
            ),
            @ApiResponse(responseCode = "403", description = "DOC_004: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404",
                    description = "DOC_001: 문서를 찾을 수 없음 / FOLDER_001: 대상 폴더가 없거나 다른 프로젝트의 폴더임")
    })
    @PatchMapping("/{id}/move")
    public ResponseEntity<DocumentMoveResponse> moveDocument(
            @Parameter(description = "옮길 문서 ID", required = true)
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody DocumentMoveRequest request
    ) {
        DocumentResult document = documentService.moveDocument(id, memberId, request.toCommand());
        return ResponseEntity.ok(DocumentMoveResponse.from(document));
    }

    @Operation(
            summary = "문서 이름 변경",
            description = "문서 제목만 바꿉니다. 본문·카테고리·위치는 건드리지 않습니다. "
                    + "사이드바 트리에서 문서 우클릭 → '이름 변경' 경로 전용이며, "
                    + "편집 화면에서 제목을 고치는 것은 문서 수정(PUT)을 씁니다. "
                    + "프로젝트 멤버면 누구나 바꿀 수 있습니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "이름 변경 성공",
                    content = @Content(schema = @Schema(implementation = DocumentRenameResponse.class))
            ),
            @ApiResponse(responseCode = "400", description = "COMMON_001: title 누락·공백 또는 300자 초과"),
            @ApiResponse(responseCode = "403", description = "DOC_004: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "DOC_001: 해당 문서를 찾을 수 없음")
    })
    @PatchMapping("/{id}")
    public ResponseEntity<DocumentRenameResponse> renameDocument(
            @Parameter(description = "이름을 바꿀 문서 ID", required = true)
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody DocumentRenameRequest request
    ) {
        DocumentResult document = documentService.renameDocument(id, memberId, request.toCommand());
        return ResponseEntity.ok(DocumentRenameResponse.from(document));
    }

    @Operation(
            summary = "문서 수정",
            description = "아카이브 문서의 카테고리·제목·내용을 수정합니다. 프로젝트 멤버면 누구나 수정할 수 있습니다. "
                    + "부분 수정이 아니라 덮어쓰기라 세 필드를 모두 보내야 합니다."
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
            @ApiResponse(responseCode = "403", description = "DOC_004: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "DOC_001: 해당 문서를 찾을 수 없음")
    })
    @PutMapping("/{id}")
    public ResponseEntity<DocumentUpdateResponse> updateDocument(
            @Parameter(description = "수정할 문서 ID", required = true)
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody DocumentUpdateRequest request
    ) {
        DocumentResult document = documentService.updateDocument(id, memberId, request.toCommand());
        return ResponseEntity.ok(DocumentUpdateResponse.from(document));
    }
}
