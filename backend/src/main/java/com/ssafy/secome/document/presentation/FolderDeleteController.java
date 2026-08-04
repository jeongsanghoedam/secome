package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.FolderDeletionService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 폴더 삭제만 담당한다. 나머지 폴더 API 는 folder/presentation 의 FolderController 에 있다.
 *
 * <p><b>왜 여기 있나</b> — 폴더 삭제는 하위 문서까지 함께 표시해야 해서 두 도메인에 걸친다.
 * 조율을 맡은 FolderDeletionService 가 document/application 에 있고(순환을 피하려면 그래야 한다),
 * 컨트롤러가 folder 쪽에 남으면 folder → document 의존이 다시 생긴다.
 * 패키지와 URL 이 다른 것은 ProjectTreeController 도 마찬가지다.
 */
@Tag(name = "Folder", description = "문서 폴더 API")
@RestController
@RequiredArgsConstructor
public class FolderDeleteController {

    private final FolderDeletionService folderDeletionService;

    @Operation(
            summary = "폴더 삭제",
            description = "폴더를 휴지통으로 보냅니다. 하위 폴더와 그 안의 문서도 함께 들어갑니다. "
                    + "행은 남아 있어 되살릴 수 있지만, 복구 화면은 아직 없습니다."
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
        folderDeletionService.deleteFolder(folderId, memberId);
        return ResponseEntity.noContent().build();
    }
}
