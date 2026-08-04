package com.ssafy.secome.ai.infrastructure;

// ai/docs/API.md 4.2 응답 형식. title 은 아는 서류면 표준 표기로 정규화된 값이고,
// content 는 '# 제목' 으로 시작하는 마크다운이다.
public record DocumentGenerateResponse(String title, String content) {
}
