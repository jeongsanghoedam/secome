package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentTreeResult;
import java.util.List;
import java.util.UUID;

public record DocumentTreeResponse(
        UUID documentId,
        String title,
        UUID parentId,
        List<DocumentTreeResponse> children
) {
    public static DocumentTreeResponse from(DocumentTreeResult document) {
        return new DocumentTreeResponse(
                document.id(),
                document.title(),
                document.parentId(),
                document.children().stream().map(DocumentTreeResponse::from).toList()
        );
    }
}
