package com.ssafy.secome.ai.application;

/**
 * 프로젝트 서류를 AI 에게 맡긴다.
 *
 * <p>구현이 하나뿐인데도 인터페이스를 두는 것은 <b>의존 방향을 뒤집기 위해서</b>다.
 * {@link SpeechTranscriber} 와 같은 이유이고 근거도 같다 —
 * {@code docs/adr/0013-outbound-port-for-external-systems.md}.
 *
 * <p>실패는 한 갈래뿐이다. 추천은 되풀이할 수 있는 계산이라 "다시 하면 되는지"를 부르는 쪽이
 * 가려야 할 일이 없다 — 사용자가 다시 누르면 그만이다. 그래서 STT 처럼 두 예외로 나누지 않고
 * 통신 실패를 그대로 올려보낸다(구현이 던지는 {@code AiServerCommunicationException}).
 */
public interface DocumentDrafter {

    /**
     * 어떤 서류를 만들면 좋을지 추천받는다. <b>수십 초가 걸린다</b> (gpt-5 실측 36~62초).
     * 트랜잭션 안에서 부르지 않는다 — 커넥션을 그 시간만큼 물고 있게 된다.
     *
     * <p>돌려주는 목록이 비어 있어도 실패가 아니다.
     */
    TemplateRecommendation recommendTemplates(ProjectBrief brief);
}
