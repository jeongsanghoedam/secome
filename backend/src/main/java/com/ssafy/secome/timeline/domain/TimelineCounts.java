package com.ssafy.secome.timeline.domain;

/**
 * 접힌 카드와 푸시 알림이 읽는 숫자들. {@code body} 를 파싱하지 않고 이것만으로 그려진다.
 *
 * <p>엔티티에 int 다섯 개를 늘어놓지 않으려고 묶었다 — 순서만 다른 인자가 다섯이면 바꿔 넣어도
 * 컴파일이 통과한다. 저장은 엔티티가 컬럼으로 편다.
 */
public record TimelineCounts(
        int meetings,
        int decisions,
        int appliedRevisions,
        int openIssues,
        int resolved) {

    /** 제안만 있는 구간(FORECAST)에는 셀 것이 없다. */
    public static TimelineCounts none() {
        return new TimelineCounts(0, 0, 0, 0, 0);
    }
}
