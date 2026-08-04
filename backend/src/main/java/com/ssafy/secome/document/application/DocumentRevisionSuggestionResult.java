package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.RevisionStatus;
import java.time.LocalDateTime;
import java.util.UUID;

public record DocumentRevisionSuggestionResult(
        Long suggestionId,
        UUID documentId,
        String documentTitle,
        RevisionStatus status,
        String originalContent,
        String suggestedContent,
        String failureReason,
        LocalDateTime createdAt
) {
    // PENDING/PROCESSING이면 아직 비교할 게 없어 본문 필드를 비운다
    public static DocumentRevisionSuggestionResult from(DocumentRevisionSuggestion suggestion) {
        boolean ready = suggestion.getStatus() != RevisionStatus.PENDING
                && suggestion.getStatus() != RevisionStatus.PROCESSING;

        return new DocumentRevisionSuggestionResult(
                suggestion.getId(),
                suggestion.getDocumentId(),
                suggestion.getDocumentTitle(),
                suggestion.getStatus(),
                ready ? suggestion.getOriginalContent() : null,
                ready ? suggestion.getSuggestedContent() : null,
                suggestion.getFailureReason(),
                suggestion.getCreatedAt()
        );
    }
}
