package com.ssafy.secome.meeting.domain;

public enum RecordingStatus {

    /** LiveKit 이 녹음 중. */
    RECORDING,

    /** 정지를 요청했고, 파일이 저장소에 올라오기를 기다리는 중. */
    STOPPING,

    /** 파일이 저장소에 올라와 변환할 수 있는 상태. */
    COMPLETED,

    /** LiveKit 이 녹음에 실패했다. 이 세션의 대화기록은 만들 수 없다. */
    FAILED
}
