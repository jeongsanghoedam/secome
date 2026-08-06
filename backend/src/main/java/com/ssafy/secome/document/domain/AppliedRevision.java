package com.ssafy.secome.document.domain;

import java.util.UUID;

/**
 * 문서에 실제로 반영된 갱신 한 건. 조회 투영용이라 본문(TEXT 두 컬럼)을 싣지 않는다 —
 * 연혁은 "무엇이 바뀌었나" 를 회의록에서 찾지, 여기서 원문을 읽지 않는다.
 *
 * <p>{@code title} 은 갱신을 요청하던 시점의 제목 스냅샷이다. 그 뒤 문서 이름이 바뀌었어도
 * 그때의 이름으로 남는 편이 연혁에는 맞다.
 *
 * <p><b>시각을 싣지 않는다.</b> 예전에는 {@code appliedAt} 이라는 이름으로 들고 다녔는데 담긴 값은
 * {@code createdAt}(제안이 만들어진 시각)이었고, 읽는 곳도 없었다. 이름과 값이 어긋난 필드는
 * 언젠가 그 이름을 믿는 코드를 부른다.
 */
public record AppliedRevision(UUID documentId, String title) {
}
