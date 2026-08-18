package com.ssafy.secome.meeting.domain;

public enum TranscriptionStatus {

    /** 변환 대기. 스케줄러가 집어갈 수 있다. */
    PENDING,

    /** 스케줄러가 선점해 변환 중. 너무 오래 머물면 버려진 것으로 보고 다시 집는다. */
    RUNNING,

    /** 발화가 저장됐다. */
    COMPLETED,

    /** 더 시도하지 않는다. 다시 해도 같은 실패이거나, 재시도 상한을 넘겼다. */
    FAILED
}
