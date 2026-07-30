package com.ssafy.secome.meeting.application;

import java.time.Instant;

/**
 * 밖에서 들어온 "녹음이 끝났다"는 소식. 벤더의 어휘를 우리 어휘로 옮긴 결과이므로, 이 타입부터는
 * 누가 보냈는지 알 필요가 없다.
 *
 * <p>성공과 실패를 한 타입으로 묶는 이유: 부르는 쪽이 "끝났다"는 사실 하나만 다루면 되고,
 * 무엇이 실패로 쳐지는지(파일이 없다·기준 시각을 모른다 등)는 번역하는 쪽의 몫이기 때문이다.
 */
public record RecordingFinished(
        String egressId,
        boolean succeeded,
        String objectKey,
        Instant startedAt,
        Instant endedAt) {

    public static RecordingFinished completed(
            String egressId, String objectKey, Instant startedAt, Instant endedAt) {
        return new RecordingFinished(egressId, true, objectKey, startedAt, endedAt);
    }

    /** 파일을 못 만들었거나, 만들었어도 실제 녹음 구간을 알 수 없는 경우. */
    public static RecordingFinished failed(String egressId) {
        return new RecordingFinished(egressId, false, null, null, null);
    }
}
