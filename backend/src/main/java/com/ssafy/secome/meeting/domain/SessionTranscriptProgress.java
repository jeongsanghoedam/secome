package com.ssafy.secome.meeting.domain;

/**
 * 세션 하나의 대화 로그가 어디까지 왔는가. 녹음과 변환이라는 두 단계를 한 눈으로 본다.
 *
 * <p>둘 중 어느 쪽도 아직 시작하지 않았을 수 있어 {@code null} 을 받는다 — 세션을 시작하지
 * 않았으면 녹음이 없고, 파일이 올라오기 전이면 대화기록이 없다.
 */
public record SessionTranscriptProgress(RecordingStatus recordingStatus, TranscriptionStatus transcriptionStatus) {

    /** 발화가 저장돼 조회할 수 있다. */
    public boolean isReady() {
        return transcriptionStatus == TranscriptionStatus.COMPLETED;
    }

    /**
     * 이 세션의 대화 로그는 다시 채워지지 않는다.
     *
     * <p>녹음이 실패했으면 변환할 파일 자체가 없고, 변환이 실패로 확정됐으면 재시도 상한을
     * 넘겼거나 다시 불러도 같은 실패다. 어느 쪽이든 스케줄러가 다시 집지 않는다.
     */
    public boolean isFailed() {
        return recordingStatus == RecordingStatus.FAILED || transcriptionStatus == TranscriptionStatus.FAILED;
    }

    /** 지금 변환이 돌고 있다. */
    public boolean isRunning() {
        return transcriptionStatus == TranscriptionStatus.RUNNING;
    }

    /** 결과가 정해졌다. 기다려도 바뀌지 않는다. */
    public boolean isFinished() {
        return isReady() || isFailed();
    }
}
