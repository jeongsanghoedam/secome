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

    /**
     * 서류 <b>한 건</b>의 초안을 받아온다. 여러 건은 부르는 쪽이 요청을 나눠 보낸다 — 한 요청에
     * 여러 서류를 담으면 응답이 길어져 뒤쪽이 껍데기가 되고 요청 하나가 수 분씩 걸린다.
     *
     * <p>추천과 마찬가지로 <b>수십 초가 걸린다</b>. 트랜잭션 안에서 부르지 않는다.
     *
     * <p>돌려주는 값은 저장해도 되는 상태임이 보장된다 — 제목이 비었거나 지나치게 길거나 본문이
     * 빈 응답은 구현이 통신 실패로 처리한다. 다만 {@link GeneratedDraft#content()} 는 마크다운이라
     * 문서 본문 형식으로 옮기는 일은 부르는 쪽 몫이다.
     */
    GeneratedDraft generateDraft(ProjectBrief brief, DraftSpec spec);
}
