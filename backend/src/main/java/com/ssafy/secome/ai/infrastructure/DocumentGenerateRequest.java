package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.InterviewQa;
import java.util.List;

// ai/docs/API.md 4.2 요청 형식. 프로젝트 설명 부분은 template-recommend 와 같은 모양이고
// (questions 라는 이름도 AI 서버 스키마 DocumentGenerateRequest 를 따른 것), 거기에 만들 서류
// 정보가 붙는다. projectName 과 title 이 비면 422 라 부르는 쪽이 반드시 채워야 한다.
public record DocumentGenerateRequest(
        String projectName,
        String projectDescription,
        List<InterviewQa> questions,
        String title,
        String description,
        List<String> siblingTitles
) {
}
