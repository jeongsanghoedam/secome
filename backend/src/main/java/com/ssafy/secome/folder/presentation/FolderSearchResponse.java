package com.ssafy.secome.folder.presentation;

import com.ssafy.secome.folder.application.FolderSearchResult;
import java.util.List;
import java.util.UUID;

public record FolderSearchResponse(
        UUID id,
        String name,
        List<String> path
) {

    public static FolderSearchResponse from(FolderSearchResult folder) {
        return new FolderSearchResponse(folder.id(), folder.name(), folder.path());
    }
}
