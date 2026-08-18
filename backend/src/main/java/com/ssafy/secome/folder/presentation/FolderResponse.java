package com.ssafy.secome.folder.presentation;

import com.ssafy.secome.folder.application.FolderResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** 폴더 한 칸. 위치(parentId)나 이름이 바뀐 뒤 그 결과를 돌려줄 때 쓴다. */
public record FolderResponse(
        UUID id,
        @Schema(description = "상위 폴더 ID. 최상위면 null", nullable = true)
        UUID parentId,
        String name
) {
    public static FolderResponse from(FolderResult folder) {
        return new FolderResponse(folder.id(), folder.parentId(), folder.name());
    }
}
