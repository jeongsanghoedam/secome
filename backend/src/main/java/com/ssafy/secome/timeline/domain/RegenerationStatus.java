package com.ssafy.secome.timeline.domain;

import java.util.List;

/** 재생성 요청 한 건의 상태. {@code PENDING}/{@code PROCESSING} 이면 아직 도는 중이다. */
public enum RegenerationStatus {

    /** 큐에 들어갔고 아직 워커가 집지 않았다. */
    PENDING,

    /** 워커가 집어 AI 를 부르는 중. 여기서 20초~2분 머문다. */
    PROCESSING,

    COMPLETED,

    FAILED;

    /** 같은 구간에 새 요청을 막는 기준 — 이 상태의 잡이 있으면 이미 도는 중이다. */
    public static List<RegenerationStatus> active() {
        return List.of(PENDING, PROCESSING);
    }
}
