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
     * 빼는 것은 하나뿐 — 질문 문구가 없는 옛 행(컬럼 추가 전 개발 데이터)이다. 무엇을 물었는지
     * 알 수 없고, 빈 {@code question} 은 AI 스키마 위반이라 그대로 보내면 422 로 요청 전체가
     * 거절돼 행 하나가 호출을 통째로 막는다.
     *
     * <p><b>답을 건너뛴 문항은 뺴지 않고 빈 답변으로 싣는다.</b> 그래야 AI 가 "이미 물어본
     * 질문"임을 알고 같은 질문을 다시 추천하지 않는다. 빼면 라운드마다 같은 질문이 되돌아온다.
     * AI 프롬프트도 이걸 전제로 만들어져 있다 — 질문 추천은 빈 답변을 "(아직 답하지 않음)"
     * 으로 읽고({@code question_recommend.py}), 템플릿 추천·초안 생성은
     * {@code qa.answer.strip()} 으로 자체 필터링하므로 그쪽 동작은 바뀌지 않는다.
     *
     * <p>null 답변이 {@code ""} 가 되는 것은 절단이 겸한다 — AI 스키마가 {@code answer: str} 라
     * null 을 422 로 거절한다.
     *
     * <p>순서는 부르는 쪽이 맞춰 놓은 그대로 둔다 — 인터뷰 진행 순서가 문답의 맥락이다.
     */
    public static ProjectBrief assemble(String projectName, String projectDescription,
            List<InterviewQa> interviewAnswers) {
        return new ProjectBrief(
                projectName,
                truncate(projectDescription, MAX_PROJECT_DESCRIPTION_LENGTH),
                interviewAnswers.stream()
                        .filter(qa -> isPresent(qa.question()))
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
