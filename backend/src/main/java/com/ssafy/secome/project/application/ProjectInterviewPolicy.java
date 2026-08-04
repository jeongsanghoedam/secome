package com.ssafy.secome.project.application;

/**
 * 프로젝트 인터뷰 문답에 걸리는 한도.
 *
 * <p>여러 곳이 같은 수를 알아야 해서 한자리에 모은다 — 저장 시점의 요청 검증과, AI 페이로드를
 * 다듬는 규칙이 같은 값을 써야 "저장되는 것 = AI 가 쓰는 것"이 성립한다.
 *
 * <p>{@code application} 에 두는 이유는 <b>여기가 양쪽에서 볼 수 있는 유일한 자리</b>여서다.
 * presentation 에 두면 다른 도메인(ai)이 참조할 때 레이어 위반이고, domain 에 두면 ai 가 타
 * 도메인의 domain 을 직접 import 해 규칙 2 위반이다. 정원 상한이 {@code ProjectMemberService}
 * 에 있는 선례와 같은 자리.
 */
public final class ProjectInterviewPolicy {

    // 프롬프트에 통째로 실리는 값이라 상한을 둔다. 질문 문구는 프론트 상수라 정상 요청은
    // 훨씬 짧고, AI 가 만든 추천 질문도 이 값으로 걸러진다.
    public static final int QUESTION_TEXT_MAX_LENGTH = 500;

    // 저장 상한과 AI 전송 절단값을 한 수로 묶는다. 상한이 없으면 챗봇이 절단 없이 프롬프트에
    // 싣는 경로가 열린다.
    public static final int ANSWER_TEXT_MAX_LENGTH = 1_000;

    /**
     * 프로젝트당 누적 문답 수. <b>건너뛴 문항도 함께 센다</b> — 그 행도 프롬프트에 실리는
     * 슬롯이기 때문이다. 유효 문답만 세면 행 수에 상한이 없어져 프롬프트가 무한정 커진다.
     *
     * <p>기본 세트 ~10 에 추천 5개씩 3~4 라운드를 더할 수 있는 크기다. 세는 기준은 <b>물리 행
     * 수 하나</b>로 단순하게 — 질문 문구가 없는 레거시 행도 포함한다. 페이로드 제외 여부로
     * 기준을 가르기 시작하면 세는 식이 두 개가 된다.
     *
     * <p>DB 제약이 아니라 검증 상수라 조정 비용이 싸다.
     */
    public static final int MAX_ANSWER_COUNT = 30;

    private ProjectInterviewPolicy() {
    }
}
