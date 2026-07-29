package com.ssafy.secome.meeting.application;

import java.util.Optional;

/**
 * 회의방의 소리를 오디오 파일로 남기는 바깥 세계. 구현은 {@code infrastructure} 에 있다.
 *
 * <p>실패를 예외로 알리지 않고 결과값으로 알린다 — 녹음은 회의의 부수 기능이라 실패해도 회의가
 * 계속돼야 하고, 계속할지 말지는 부르는 유스케이스가 정한다.
 */
public interface RoomRecorder {

    /**
     * 방의 소리를 하나로 섞어 녹음하기 시작한다.
     *
     * @param objectPath 저장소에 남길 경로. 확장자는 구현이 코덱에 맞춰 붙인다.
     * @return 나중에 이 녹음을 가리킬 식별자. 걸지 못했으면 비어 있다.
     */
    Optional<String> startAudioRecording(String roomName, String objectPath);

    /** 녹음을 끊는다. 끊지 못해도 알리지 않는다 — 부르는 쪽이 할 수 있는 일이 없다. */
    void stopRecording(String recordingId);
}
