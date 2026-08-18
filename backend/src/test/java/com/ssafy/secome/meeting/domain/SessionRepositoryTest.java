package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class SessionRepositoryTest {

    private static final Instant BASE = Instant.parse("2026-07-31T01:00:00Z");

    @Autowired
    private SessionRepository sessionRepository;

    @Autowired
    private SessionRecordingRepository sessionRecordingRepository;

    @Autowired
    private SessionTranscriptionRepository sessionTranscriptionRepository;

    @Test
    @DisplayName("세션을 저장하고 회의별로 조회한다")
    void 저장_후_회의별_조회() {
        sessionRepository.saveAll(List.of(
                Session.create(10L, "주제A", 20, List.of("목표1")),
                Session.create(10L, "주제B", 30, List.of("목표2")),
                Session.create(11L, "주제C", 15, List.of("목표3")))
        );

        List<Session> found = sessionRepository.findByMeetingId(10L);

        assertThat(found)
                .extracting(Session::getTopic)
                .containsExactlyInAnyOrder("주제A", "주제B");
    }

    @Test
    @DisplayName("회의별로 세션을 삭제한다")
    void 회의별_삭제() {
        sessionRepository.saveAll(List.of(
                Session.create(10L, "주제A", 20, List.of("목표1")),
                Session.create(11L, "주제C", 15, List.of("목표3")))
        );

        sessionRepository.deleteByMeetingId(10L);

        assertThat(sessionRepository.findByMeetingId(10L)).isEmpty();
        assertThat(sessionRepository.findByMeetingId(11L)).hasSize(1);
    }

    @Test
    @DisplayName("id 오름차순(등록 순서)으로 정렬해 반환한다")
    void id_순서로_정렬() {
        Session first = sessionRepository.save(Session.create(10L, "주제A", 20, List.of("목표1")));
        Session second = sessionRepository.save(Session.create(10L, "주제B", 30, List.of("목표2")));

        List<Session> found = sessionRepository.findByMeetingIdOrderById(10L);

        assertThat(found).extracting(Session::getId).containsExactly(first.getId(), second.getId());
    }

    private Session 세션(Long meetingId, String topic) {
        return sessionRepository.save(Session.create(meetingId, topic, 20, List.of("목표")));
    }

    private SessionRecording 녹음(Session session) {
        return sessionRecordingRepository.save(SessionRecording.start(session.getId(), "eg-" + session.getTopic()));
    }

    private SessionRecording 파일_올라온_녹음(Session session) {
        SessionRecording recording = 녹음(session);
        recording.complete("recordings/" + session.getTopic() + ".mp4", BASE, BASE.plusSeconds(600));
        return recording;
    }

    private SessionTranscription 선점된_대화기록(SessionRecording recording) {
        SessionTranscription transcription =
                sessionTranscriptionRepository.save(SessionTranscription.register(recording.getId()));
        transcription.start(BASE, Duration.ofMinutes(15));
        return transcription;
    }

    @Test
    @DisplayName("녹음도 대화기록도 없는 세션까지 세어 준다")
    void 시작_전_세션도_포함() {
        세션(10L, "시작 전");
        파일_올라온_녹음(세션(10L, "파일만 올라옴"));

        assertThat(sessionRepository.findTranscriptProgressByMeetingId(10L))
                .extracting(SessionTranscriptProgress::recordingStatus, SessionTranscriptProgress::transcriptionStatus)
                .containsExactlyInAnyOrder(
                        tuple(null, null), tuple(RecordingStatus.COMPLETED, null));
    }

    @Test
    @DisplayName("세션마다 녹음과 변환이 어디까지 왔는지 알려준다")
    void 세션별_진행_상태() {
        녹음(세션(10L, "녹음 중"));
        선점된_대화기록(파일_올라온_녹음(세션(10L, "변환 중")));
        선점된_대화기록(파일_올라온_녹음(세션(10L, "변환 완료"))).complete();

        assertThat(sessionRepository.findTranscriptProgressByMeetingId(10L))
                .extracting(SessionTranscriptProgress::recordingStatus, SessionTranscriptProgress::transcriptionStatus)
                .containsExactlyInAnyOrder(
                        tuple(RecordingStatus.RECORDING, null),
                        tuple(RecordingStatus.COMPLETED, TranscriptionStatus.RUNNING),
                        tuple(RecordingStatus.COMPLETED, TranscriptionStatus.COMPLETED));
    }

    @Test
    @DisplayName("다른 회의의 세션은 딸려오지 않는다")
    void 다른_회의_제외() {
        파일_올라온_녹음(세션(10L, "내 세션"));
        파일_올라온_녹음(세션(11L, "남의 세션"));

        assertThat(sessionRepository.findTranscriptProgressByMeetingId(10L)).hasSize(1);
    }
}
