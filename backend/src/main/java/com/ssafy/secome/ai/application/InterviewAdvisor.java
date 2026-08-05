package com.ssafy.secome.ai.application;

import java.util.List;

/**
 * 프로젝트를 더 알아보기 위해 무엇을 더 물으면 좋을지 AI 에게 받아온다.
 *
 * <p>구현이 하나뿐인데도 인터페이스를 두는 것은 <b>의존 방향을 뒤집기 위해서</b>다
 * ({@code docs/adr/0013-outbound-port-for-external-systems.md}). {@link DocumentDrafter} 에
 * 메서드를 얹지 않은 이유는 <b>포트가 부르는 쪽 언어를 따르기 때문</b>이다 — 질문 추천은
 * 서류에 관한 일이 아니라 인터뷰에 관한 일이다.
 *
 * <p>실패는 한 갈래뿐이다. 되풀이할 수 있는 계산이라 "다시 하면 되는지"를 부르는 쪽이 가릴 일이
 * 없다 — 사용자가 다시 누르면 그만이다. 통신 실패를 그대로 올려보낸다
 * ({@code AiServerCommunicationException}).
 */
public interface InterviewAdvisor {

    /**
     * 이미 물어본 것과 겹치지 않는 질문을 <b>최대 5개</b> 받아온다. 가벼운 모델이라 수 초 수준이다.
     *
     * <p><b>빈 목록도 정상이다</b> — "더 물을 것이 없다"는 뜻이라 부르는 쪽이 실패로 다루지 않는다.
     *
     * <p>{@code brief} 에는 <b>건너뛴 문답도 함께</b> 실려야 한다. 그래야 AI 가 이미 노출한 질문을
     * 다시 추천하지 않는다 — {@link ProjectBriefAssembler} 가 그렇게 만든다.
     *
     * <p>돌려주는 질문은 전부 저장 가능한 상태다: 공백이 아니고 저장 상한 이내로 정제돼 있다.
     */
    List<String> recommendQuestions(ProjectBrief brief);
}
