package com.ssafy.secome.ai.application;

/**
 * AI 가 써낸 서류 초안.
 *
 * @param title   <b>주문한 제목과 다를 수 있다.</b> 아는 서류면 AI 가 표준 표기로 고쳐서 준다
 *                ({@code "프로젝트기획서"} → {@code "프로젝트 기획서"}). 저장도 표시도 이 값을
 *                따라야 표기가 흩어지지 않는다
 * @param content <b>마크다운</b>이다. 문서 본문은 HTML 이라 저장 전에 변환해야 한다
 */
public record GeneratedDraft(String title, String content) {
}
