package com.ssafy.secome.ai.application;

// 프로젝트 생성 인터뷰의 문답 한 쌍. 질문에 식별 키가 없는 것은 질문 세트가 프론트 상수라
// 서버가 문구만 스냅샷으로 받기 때문이다.
public record InterviewQa(String question, String answer) {
}
