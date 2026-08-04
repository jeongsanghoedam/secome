package com.ssafy.secome.document.presentation;

import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.ai.application.TemplateSuggestion;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "만들면 좋을 서류 추천. 두 목록이 모두 비어도 정상 응답이다")
public record TemplateRecommendationsResponse(
        @Schema(description = "꼭 필요한 서류") List<Template> recommendedTemplates,
        @Schema(description = "있으면 좋은 서류") List<Template> additionalTemplates
) {

    // 추천 서류 한 줄. 이 title 과 description 을 그대로 초안 생성 요청에 넘길 수 있다.
    public record Template(String title, String description) {

        // 초안 요청의 @Size 와 계약을 맞춘다 — 추천으로 받은 값을 그대로 되실었는데 우리 API 가
        // 400 으로 거절하는 자기모순을 막는다. AI 실측 최대 38자라 실제로 잘릴 일은 없다.
        private static String fitToDraftRequest(String description) {
            if (description == null || description.length() <= AiDraftRequest.DESCRIPTION_MAX_LENGTH) {
                return description;
            }
            return description.substring(0, AiDraftRequest.DESCRIPTION_MAX_LENGTH);
        }

        public static Template from(TemplateSuggestion suggestion) {
            return new Template(suggestion.title(), fitToDraftRequest(suggestion.description()));
        }
    }

    public static TemplateRecommendationsResponse from(TemplateRecommendation recommendation) {
        return new TemplateRecommendationsResponse(
                recommendation.recommended().stream().map(Template::from).toList(),
                recommendation.additional().stream().map(Template::from).toList());
    }
}
