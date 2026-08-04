package com.ssafy.secome.ai.application;

/**
 * 프로젝트에 대해 묻는 말에 답하는 바깥 세계. 프로젝트 문서를 근거로 답하고, 출처를 답변 안에
 * 마크다운 링크로 박아 준다.
 *
 * <p>구현이 하나뿐인데도 인터페이스를 두는 것은 <b>의존 방향을 뒤집기 위해서</b>다
 * ({@code docs/adr/0013-outbound-port-for-external-systems.md}).
 *
 * <p><b>이 포트는 문서를 다루지 않는다.</b> 검색은 바깥이 알아서 하고, 우리는 질문과 요청자만
 * 넘긴다. 그래서 이 기능이 {@code document} 가 아니라 {@code ai} 에 있다
 * ({@code docs/adr/0014-thin-project-assistant-integration.md}).
 *
 * <p>실패는 두 갈래로만 알린다. 부르는 쪽이 HTTP 상태 같은 바깥 사정을 다시 들여다보지 않고
 * 사용자에게 무엇을 안내할지 정할 수 있어야 하기 때문이다.
 */
public interface ProjectAssistant {

    /**
     * 돌려주는 것은 <b>마크다운 문자열</b>이다. 출처 링크가 그 안에 섞여 있고, 별도의 출처 목록은
     * 없다. 우리는 이 문자열을 손대지 않는다 — 링크 형식은 바깥이 소유한다.
     *
     * @throws AssistantUnavailableException   다시 물으면 될 수도 있다
     * @throws AssistantSearchTooLongException 다시 물어도 같다. 질문을 좁혀야 한다
     */
    String answer(AssistantQuestion question);
}
