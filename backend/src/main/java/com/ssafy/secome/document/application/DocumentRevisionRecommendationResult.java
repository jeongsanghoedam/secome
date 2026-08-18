package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import java.util.UUID;

// 갱신을 추천하는 문서 한 건
public record DocumentRevisionRecommendationResult(UUID documentId, String title, DocumentCategory category) {

    public static DocumentRevisionRecommendationResult from(Document document) {
        return new DocumentRevisionRecommendationResult(document.getId(), document.getTitle(), document.getCategory());
    }
}
