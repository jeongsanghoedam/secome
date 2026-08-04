package com.ssafy.secome.ai.application;

import java.util.List;

/**
 * 추천 결과. 꼭 필요한 것과 있으면 좋은 것으로 나뉜다.
 *
 * <p><b>둘 다 비어 있어도 정상이다</b> — 카탈로그 밖 제목을 AI 서버가 걸러낸 결과일 수 있다.
 * 부르는 쪽은 이걸 실패로 다루지 않는다.
 */
public record TemplateRecommendation(List<TemplateSuggestion> recommended, List<TemplateSuggestion> additional) {

    public TemplateRecommendation {
        recommended = recommended == null ? List.of() : List.copyOf(recommended);
        additional = additional == null ? List.of() : List.copyOf(additional);
    }
}
