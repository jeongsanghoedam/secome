package com.ssafy.secome.document.domain;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 문서에 실제로 반영된 갱신 한 건. 조회 투영용이라 본문(TEXT 두 컬럼)을 싣지 않는다 —
 * 연혁은 "무엇이 바뀌었나" 를 회의록에서 찾지, 여기서 원문을 읽지 않는다.
 *
 * <p>{@code title} 은 갱신을 요청하던 시점의 제목 스냅샷이다. 그 뒤 문서 이름이 바뀌었어도
 * 그때의 이름으로 남는 편이 연혁에는 맞다.
 */
public record AppliedRevision(UUID documentId, String title, LocalDateTime appliedAt) {
}
