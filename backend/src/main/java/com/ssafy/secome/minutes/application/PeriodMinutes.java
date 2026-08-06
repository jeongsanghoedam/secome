package com.ssafy.secome.minutes.application;

/**
 * 다른 도메인이 보는 회의록 한 건. 연혁이 읽는 것은 제목과 본문뿐이라 그 둘만 연다 —
 * 작성자·수정 시각까지 열면 이 창구가 회의록 전부를 여는 문이 된다.
 */
public record PeriodMinutes(Long meetingId, String title, String content) {
}
