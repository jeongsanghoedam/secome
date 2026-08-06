package com.ssafy.secome.ai.application;

/** AI 에 보내는 회의록 한 건. 연혁 요약의 근거는 이것뿐이다. */
public record TimelineMeetingNote(String title, String content) {
}
