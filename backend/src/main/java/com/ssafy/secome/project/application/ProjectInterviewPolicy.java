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

    private ProjectInterviewPolicy() {
    }
}
