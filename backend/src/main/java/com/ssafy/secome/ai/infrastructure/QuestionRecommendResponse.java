package com.ssafy.secome.ai.infrastructure;

import java.util.List;

// ai/docs/API.md 질문 추천 응답 형식. 원소가 recommendQuestion 하나뿐인 객체라, 부르는 쪽에
// 넘길 때는 껍데기를 벗겨 문자열 목록으로 평탄화한다 (AiServerClient).
public record QuestionRecommendResponse(List<Question> questions) {

    public record Question(String recommendQuestion) {
    }
}
