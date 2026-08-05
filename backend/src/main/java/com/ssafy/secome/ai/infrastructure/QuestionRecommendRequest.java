package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.InterviewQa;
import java.util.List;

// ai/docs/API.md 질문 추천 요청 형식. AI 쪽 스키마(QuestionRecommendRequest)가 템플릿 추천을
// 그대로 상속해서 본문 모양이 같다 — 필드 이름 questions 도 저쪽을 따른 것이다.
// projectName 이 비면 422 라, 부르는 쪽이 반드시 채워야 한다.
public record QuestionRecommendRequest(
        String projectName,
        String projectDescription,
        List<InterviewQa> questions
) {
}
