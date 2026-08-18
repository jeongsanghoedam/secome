package com.ssafy.secome.ai.application;

import java.util.List;

/**
 * 어떤 프로젝트인지를 AI 에게 설명하는 한 묶음. 추천과 초안 생성이 같은 것을 근거로 삼는다.
 *
 * <p>여기 담기는 값은 이미 걸러지고 잘린 상태여야 한다 — 빈 답변 제외·길이 절단 같은 규칙은
 * 이걸 만드는 쪽 책임이다. 이 record 는 규칙을 알지 못한다.
 */
public record ProjectBrief(String projectName, String projectDescription, List<InterviewQa> interviewAnswers) {

    // 인터뷰를 건너뛴 프로젝트는 이름·설명만으로 부른다. 부르는 쪽마다 null 을 살피지 않도록 여기서 막는다.
    public ProjectBrief {
        interviewAnswers = interviewAnswers == null ? List.of() : List.copyOf(interviewAnswers);
    }
}
