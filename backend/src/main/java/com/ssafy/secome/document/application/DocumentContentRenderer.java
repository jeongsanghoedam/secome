package com.ssafy.secome.document.application;

/**
 * AI 가 마크다운으로 준 초안 본문을, 문서에 저장할 형태로 옮긴다.
 *
 * <p>구현이 하나뿐인데도 인터페이스를 두는 것은 <b>의존 방향을 뒤집기 위해서</b>다.
 * {@code application} 이 변환 라이브러리를 직접 import 하면 의존이 안쪽으로만 흐른다는 규칙이
 * 깨진다({@code AGENTS.md} 레이어 표가 라이브러리 연결을 infrastructure 책임으로 정의한다).
 * 근거는 {@code docs/adr/0013-outbound-port-for-external-systems.md} 로 같다.
 *
 * <p>문서 본문이 HTML 인 것은 에디터(TipTap)가 그 형식으로 읽고 쓰기 때문이다. AI 응답을 그대로
 * 저장하면 마크다운 문법이 글자로 노출된다.
 */
public interface DocumentContentRenderer {

    /**
     * 마크다운을 문서 본문 HTML 로 바꾼다.
     *
     * <p><b>첫 H1 은 지운다.</b> AI 는 {@code # 제목} 으로 시작하는 본문을 주는데, 제목은 문서의
     * {@code title} 로 따로 저장돼 화면에 이미 나오므로 본문에 또 있으면 중복이다.
     *
     * <p>그래서 <b>돌려주는 값이 빈 문자열일 수 있다</b> — AI 가 제목 한 줄만 준 경우다. 저장할
     * 내용이 없다는 뜻이므로 부르는 쪽이 실패로 다뤄야 한다.
     */
    String toHtml(String markdown);
}
