package com.ssafy.secome.document.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.document.application.DocumentRevisionSuggestionResult;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record DocumentRevisionSuggestionsResponse(List<Item> suggestions) {

    public record Item(
            Long suggestionId,
            UUID documentId,
            String documentTitle,
            String status,
            String originalContent,
            String suggestedContent,
            String failureReason,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
            LocalDateTime createdAt
    ) {
        public static Item from(DocumentRevisionSuggestionResult result) {
            return new Item(
                    result.suggestionId(),
                    result.documentId(),
                    result.documentTitle(),
                    result.status().name(),
                    result.originalContent(),
                    result.suggestedContent(),
                    result.failureReason(),
                    result.createdAt()
            );
        }
    }

    public static DocumentRevisionSuggestionsResponse from(List<DocumentRevisionSuggestionResult> results) {
        return new DocumentRevisionSuggestionsResponse(results.stream().map(Item::from).toList());
    }
}
