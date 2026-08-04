package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentRevisionRecommendationResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

public record DocumentRevisionRecommendationsResponse(List<Item> recommendations) {

    // 추천 문서 한 줄
    public record Item(
            UUID documentId,
            String title,
            @Schema(description = "문서 카테고리",
                    allowableValues = {"PLANNING", "SPECIFICATION", "RETROSPECTIVE", "OTHER"})
            String category
    ) {
        public static Item from(DocumentRevisionRecommendationResult result) {
            return new Item(result.documentId(), result.title(), result.category().name());
        }
    }

    public static DocumentRevisionRecommendationsResponse from(List<DocumentRevisionRecommendationResult> results) {
        return new DocumentRevisionRecommendationsResponse(results.stream().map(Item::from).toList());
    }
}
