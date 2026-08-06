package com.ssafy.secome.timeline.domain;

/**
 * 연혁 항목의 종류. 같은 구간에 둘이 공존한다 — 지난주에 만들어 둔 이번 주 {@code FORECAST} 와,
 * 이번 주가 끝난 뒤 만든 {@code ACTUAL} 이 나란히 남는다. 그 공존이 제안 채점의 기준선이다.
 */
public enum EntryKind {

    /** 이미 지났거나 진행 중인 구간의 요약. */
    ACTUAL,

    /** 아직 오지 않은 구간의 제안. 그 구간이 도래하면 얼어붙는다. */
    FORECAST
}
