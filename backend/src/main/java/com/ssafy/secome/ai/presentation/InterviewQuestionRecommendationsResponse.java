package com.ssafy.secome.ai.presentation;

import com.ssafy.secome.ai.application.InterviewQuestionRecommendation;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "더 물어볼 질문과 남은 여유. 질문이 비어도 정상 응답이다")
public record InterviewQuestionRecommendationsResponse(

        @Schema(description = "더 물으면 좋을 질문. 빈 배열은 \"더 물을 것 없음\"이라는 정상 신호",
                example = "[\"타깃 사용자 그룹과 그들의 요구 사항은 무엇인가요?\"]")
        List<String> questions,

        @Schema(description = "지금까지 쌓인 문답 수. 조회 시점 스냅샷이라, 그 사이 다른 추가가 끼면 어긋날 수 있다",
                example = "10")
        int totalCount,

        @Schema(description = "프로젝트당 담을 수 있는 최대 문답 수. 이 값을 하드코딩하지 말 것", example = "30")
        int maxCount
) {

    public static InterviewQuestionRecommendationsResponse from(InterviewQuestionRecommendation recommendation) {
        return new InterviewQuestionRecommendationsResponse(
                recommendation.questions(), recommendation.totalCount(), recommendation.maxCount());
    }
}
