package com.ssafy.secome.meeting.domain;

import java.util.List;

/**
 * 회의 하나의 대화 로그 상태.
 *
 * <p>녹음은 세션마다 따로 돌아서 상태도 세션마다 있는데, 조회하는 쪽은 회의 단위로 하나만
 * 본다. 그 접는 규칙이 여기 있다.
 */
public enum MeetingTranscriptStatus {

    /** 아직 아무것도 변환되지 않았다. 회의 중이거나 파일을 기다리는 중. */
    PENDING,

    /** 변환이 돌고 있다. 일부는 이미 조회할 수 있다. */
    PROCESSING,

    /** 모든 세션의 발화가 있다. */
    READY,

    /** 일부 세션의 대화 로그를 영구히 잃었다. 나머지는 조회할 수 있다. */
    PARTIAL,

    /** 모든 세션의 대화 로그를 영구히 잃었다. */
    FAILED;

    /**
     * 세션별 진행 상태를 회의 하나의 상태로 접는다.
     *
     * <p>아직 끝나지 않은 세션이 하나라도 있으면 결과를 확정하지 않는다 — 지금 실패로 보이는
     * 세션이 다음 주기에 성공할 수 있어서, 여기서 {@code PARTIAL} 을 내면 곧 뒤집힌다.
     */
    public static MeetingTranscriptStatus of(List<SessionTranscriptProgress> progresses) {
        boolean anyRunning = progresses.stream().anyMatch(SessionTranscriptProgress::isRunning);
        boolean anyReady = progresses.stream().anyMatch(SessionTranscriptProgress::isReady);
        boolean anyFailed = progresses.stream().anyMatch(SessionTranscriptProgress::isFailed);

        if (progresses.isEmpty() || !progresses.stream().allMatch(SessionTranscriptProgress::isFinished)) {
            // 손댄 흔적이 하나도 없을 때만 PENDING 이다. 발화가 이미 있는데 PENDING 이라고 하면
            // 조회하는 쪽이 "아직 아무것도 없다"로 읽고 내려간 발화를 버린다.
            return anyRunning || anyReady || anyFailed ? PROCESSING : PENDING;
        }
        if (!anyFailed) {
            return READY;
        }
        return anyReady ? PARTIAL : FAILED;
    }
}
