package com.ssafy.secome.document.application;

import java.util.UUID;

/**
 * 다른 도메인이 보는 "그 구간에 바뀐 문서" 한 건. {@code AppliedRevision}(domain) 을 그대로
 * 넘기지 않는 이유는, 그것이 document 도메인의 표현이라 받는 쪽이 그 도메인의
 * 변경에 묶이기 때문이다 (ADR 0019).
 *
 * <p>{@code title} 은 갱신을 요청하던 시점의 제목 스냅샷이다. <b>AI 에 보내는 제목과 같은
 * 값이어야 한다</b> — 화면이 그 제목으로 링크를 건다.
 */
public record AppliedDocument(UUID id, String title) {
}
