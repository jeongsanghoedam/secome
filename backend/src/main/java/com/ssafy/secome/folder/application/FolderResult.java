package com.ssafy.secome.folder.application;

import com.ssafy.secome.folder.domain.Folder;
import java.time.LocalDateTime;
import java.util.UUID;

/** 엔티티가 presentation 까지 넘어가지 않도록, application 이 내보내는 폴더 표현. */
public record FolderResult(
        UUID id,
        Long projectId,
        UUID parentId,
        String name,
        LocalDateTime createdAt
) {

    public static FolderResult from(Folder folder) {
        return new FolderResult(
                folder.getId(),
                folder.getProjectId(),
                folder.getParentId(),
                folder.getName(),
                folder.getCreatedAt()
        );
    }
}
