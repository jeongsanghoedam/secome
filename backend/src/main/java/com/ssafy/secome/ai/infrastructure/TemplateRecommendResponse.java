package com.ssafy.secome.ai.infrastructure;

import java.util.List;

// ai/docs/API.md 4.3 응답 형식. 원소는 title/description 두 키뿐이다.
public record TemplateRecommendResponse(
        List<Template> recommendedTemplates,
        List<Template> additionalTemplates
) {

    public record Template(String title, String description) {
    }
}
