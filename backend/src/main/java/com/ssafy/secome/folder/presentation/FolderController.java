package com.ssafy.secome.folder.presentation;

import com.ssafy.secome.folder.application.FolderResult;
import com.ssafy.secome.folder.application.FolderService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Folder", description = "문서 폴더 API")
@RestController
@RequiredArgsConstructor
public class FolderController {

    private final FolderService folderService;

    @Operation(
            summary = "폴더 생성",
            description = "프로젝트 안에 문서를 담을 폴더를 만듭니다. parentId 를 생략하면 최상위 폴더가 됩니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "폴더 생성 성공",
                    content = @Content(schema = @Schema(implementation = FolderCreateResponse.class))
            ),
            @ApiResponse(responseCode = "400", description = "COMMON_001: 폴더 이름 누락 또는 255자 초과"),
            @ApiResponse(responseCode = "403", description = "FOLDER_002: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "PROJECT_007: 프로젝트 없음 / FOLDER_001: 상위 폴더가 이 프로젝트에 없음")
    })
    @PostMapping("/projects/{projectId}/folders")
    public ResponseEntity<FolderCreateResponse> createFolder(
            @Parameter(description = "프로젝트 ID", required = true)
            @PathVariable("projectId") Long projectId,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody FolderCreateRequest request
    ) {
        FolderResult folder = folderService.createFolder(projectId, memberId, request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(FolderCreateResponse.from(folder));
    }

    @Operation(
            summary = "폴더 삭제",
            description = "폴더를 삭제합니다. 하위 폴더와 그 안의 문서가 모두 함께 삭제되며 되돌릴 수 없습니다."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "폴더 삭제 성공"),
            @ApiResponse(responseCode = "403", description = "FOLDER_002: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "FOLDER_001: 폴더를 찾을 수 없음")
    })
    @DeleteMapping("/folders/{folderId}")
    public ResponseEntity<Void> deleteFolder(
            @Parameter(description = "폴더 ID", required = true)
            @PathVariable("folderId") UUID folderId,
            @AuthenticationPrincipal Long memberId
    ) {
        folderService.deleteFolder(folderId, memberId);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "폴더 이동",
            description = "폴더를 다른 폴더 아래로 옮깁니다. 하위 폴더와 그 안의 문서는 함께 따라갑니다. "
                    + "parentId 를 null 로 보내면 최상위로 올라갑니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "폴더 이동 성공",
                    content = @Content(schema = @Schema(implementation = FolderResponse.class))
            ),
            @ApiResponse(responseCode = "403", description = "FOLDER_002: 해당 프로젝트의 멤버가 아님"),
            @ApiResponse(responseCode = "404", description = "FOLDER_001: 옮길 폴더 또는 대상 상위 폴더가 없음"),
            @ApiResponse(responseCode = "409", description = "FOLDER_003: 자기 자신이나 하위 폴더로는 옮길 수 없음")
    })
    @PatchMapping("/folders/{folderId}/move")
    public ResponseEntity<FolderResponse> moveFolder(
            @Parameter(description = "옮길 폴더 ID", required = true)
            @PathVariable("folderId") UUID folderId,
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody FolderMoveRequest request
    ) {
        FolderResult folder = folderService.moveFolder(folderId, memberId, request.toCommand());
        return ResponseEntity.ok(FolderResponse.from(folder));
    }
}
