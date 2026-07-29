package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.SessionRecording;
import com.ssafy.secome.meeting.domain.SessionRecordingRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 세션 녹음을 걸고 끊는다. 세션 시작·종료 유스케이스가 부르는 진입점이며, 부르는 쪽은 녹음이
 * 어디에 어떻게 저장되는지 알 필요가 없다.
 *
 * <p>녹음 실패가 회의 진행을 막지 않는다 — 예외를 던지지 않고 로그만 남긴다. 녹음되지 않은
 * 세션은 {@link SessionRecording} 이 없는 것으로 표현된다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionRecorder {

    private final RoomRecorder roomRecorder;
    private final SessionRecordingRepository sessionRecordingRepository;

    public void start(Long meetingId, Long sessionId) {
        Optional<String> recordingId =
                roomRecorder.startAudioRecording(meetingId.toString(), objectPath(meetingId, sessionId));

        if (recordingId.isEmpty()) {
            log.error("세션 녹음을 시작하지 못했습니다. 이 세션의 대화기록은 만들 수 없습니다. sessionId={}", sessionId);
            return;
        }
        sessionRecordingRepository.save(SessionRecording.start(sessionId, recordingId.get()));
    }

    public void stop(Long sessionId) {
        Optional<SessionRecording> found = sessionRecordingRepository.findBySessionId(sessionId);
        if (found.isEmpty()) {
            // 녹음이 시작되지 않은 세션. 시작 실패를 삼켰으므로 정상 경로다.
            return;
        }
        SessionRecording recording = found.get();
        if (!recording.isRecording()) {
            return;
        }

        recording.requestStop();
        sessionRecordingRepository.save(recording);
        roomRecorder.stopRecording(recording.getEgressId());
    }

    // 저장소를 사람이 뒤질 때 어느 회의의 어느 세션인지 보이게 한다.
    private String objectPath(Long meetingId, Long sessionId) {
        return "meetings/%d/sessions/%d".formatted(meetingId, sessionId);
    }
}
