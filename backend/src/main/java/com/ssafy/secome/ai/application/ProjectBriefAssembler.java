package com.ssafy.secome.ai.application;

import com.ssafy.secome.project.application.ProjectInterviewPolicy;
import java.util.List;

/**
 * 프로젝트 정보를 AI 에 보낼 형태로 다듬는다.
 *
 * <p>규칙이 한자리에 있어야 하는 이유는 <b>소비자가 여럿</b>이기 때문이다 — 템플릿 추천, 초안
 * 생성, 인터뷰 추천 질문이 모두 같은 근거를 쓴다. 두 곳으로 복사되는 순간 어느 API 가 무엇을
 * 보냈는지가 갈라진다.
 *
 * <p>규칙이 {@code ai} 패키지에 있는 근거는 <b>"AI 에 보낼 것을 다듬는 규칙"이라 소유가 ai</b>
 * 라서다. 자기 record 를 {@link InterviewQa} 로 옮기는 일은 부르는 쪽 책임이다(AGENTS.md 규칙 2)
 * — 그래서 입력이 도메인 record 가 아니라 이미 변환된 문답 목록이다.
 *
 * <p>주입하지 않고 정적 메서드로 두는 것은 상태가 없는 순수 함수여서다.
 */
public final class ProjectBriefAssembler {

    // 우리가 보내는 길이의 안전판. AI 와 협의한 값이 아니라 백엔드가 정한 상한이다.
    // 프로젝트 설명은 인터뷰 문답과 달리 저장 시점 상한이 없어 여기서만 막는다.
    private static final int MAX_PROJECT_DESCRIPTION_LENGTH = 2_000;

    private ProjectBriefAssembler() {
    }

    /**
     * 빼는 것 둘 — 답을 건너뛴 문항은 근거가 되지 못하고, 질문 문구가 없는 옛 행(컬럼 추가 전
     * 개발 데이터)은 무엇을 물었는지 알 수 없다. 문구가 빈 문항을 그대로 보내면 AI 서버가 422 로
     * 요청 전체를 거절하므로(빈 question 은 스키마 위반), 답변만 남은 행 하나가 호출을 통째로 막는다.
     *
     * <p>순서는 부르는 쪽이 맞춰 놓은 그대로 둔다 — 인터뷰 진행 순서가 문답의 맥락이다.
     */
    public static ProjectBrief assemble(String projectName, String projectDescription,
            List<InterviewQa> interviewAnswers) {
        return new ProjectBrief(
                projectName,
                truncate(projectDescription, MAX_PROJECT_DESCRIPTION_LENGTH),
                interviewAnswers.stream()
                        .filter(qa -> isPresent(qa.question()) && isPresent(qa.answer()))
                        .map(qa -> new InterviewQa(
                                qa.question(),
                                truncate(qa.answer(), ProjectInterviewPolicy.ANSWER_TEXT_MAX_LENGTH)))
                        .toList());
    }

    private static boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

    // 설명 없는 프로젝트는 빈 문자열로 보낸다 — AI 서버의 projectDescription 기본값과 같다.
    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
