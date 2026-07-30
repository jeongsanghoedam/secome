package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.SessionRecording;
import com.ssafy.secome.meeting.domain.SessionRecordingRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 밖에서 들어온 완료 소식으로 녹음 결과를 확정한다.
 *
 * <p>모르는 녹음도, 이미 확정된 녹음도 조용히 넘긴다. 소식은 우리가 요청해서 받는 것이 아니므로
 * 중복이나 미지의 녹음은 오류가 아니라 정상 입력이다 — 여기서 예외를 던지면 그것이 그대로
 * 응답 실패가 되어 LiveKit 이 같은 소식을 무한히 다시 보낸다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FinishSessionRecordingService {

    private final SessionRecordingRepository sessionRecordingRepository;

    @Transactional
    public void apply(RecordingFinished finished) {
        Optional<SessionRecording> found = sessionRecordingRepository.findByEgressId(finished.egressId());
        if (found.isEmpty()) {
            log.info("모르는 녹음의 완료 소식을 받았습니다. egressId={}", finished.egressId());
            return;
        }

        SessionRecording recording = found.get();
        if (recording.isFinished()) {
            return;
        }

        if (finished.succeeded()) {
            recording.complete(finished.objectKey(), finished.startedAt(), finished.endedAt());
        } else {
            log.warn("녹음을 실패로 확정합니다. 이 세션의 대화기록은 만들 수 없습니다. egressId={}", finished.egressId());
            recording.fail();
        }
        sessionRecordingRepository.save(recording);
    }
}
