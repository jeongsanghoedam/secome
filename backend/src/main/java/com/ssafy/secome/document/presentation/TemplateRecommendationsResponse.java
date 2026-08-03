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

    // 추천 서류 한 줄. 이 title 을 그대로 초안 생성 요청에 넘길 수 있다.
    public record Template(String title, String description) {

        public static Template from(TemplateSuggestion suggestion) {
            return new Template(suggestion.title(), suggestion.description());
        }
    }

    public static TemplateRecommendationsResponse from(TemplateRecommendation recommendation) {
        return new TemplateRecommendationsResponse(
                recommendation.recommended().stream().map(Template::from).toList(),
                recommendation.additional().stream().map(Template::from).toList());
    }
}
