package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.InterviewQa;
import java.util.List;

// ai/docs/API.md 4.3 요청 형식. 필드 이름이 questions 인 것은 AI 서버 스키마
// (ai/documents/schemas.py DocumentTemplateRecommendRequest)가 그래서다 — 우리 쪽 언어로는
// 인터뷰 문답이지만 이 record 는 JSON 매핑용이라 저쪽 이름을 따른다.
// projectName 이 비면 422 라, 부르는 쪽이 프로젝트 이름을 반드시 채워야 한다.
public record TemplateRecommendRequest(String projectName, String projectDescription, List<InterviewQa> questions) {
}
