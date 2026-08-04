package com.ssafy.secome.project.application;

// 다른 도메인에 인터뷰 문답을 넘길 때 쓰는 형태. 엔티티를 그대로 넘기면 project 의 필드 하나에
// 부르는 쪽이 묶인다(AGENTS.md 규칙 2). 목록 자체가 인터뷰 순서라 sort_order 는 내보내지 않는다.
public record InterviewAnswerResult(String questionText, String answerText) {
}
