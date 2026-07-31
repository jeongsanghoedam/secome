package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class SessionUtteranceRepositoryTest {

    private static final Instant BASE = Instant.parse("2026-07-31T01:00:00Z");

    @Autowired
    private SessionRepository sessionRepository;

    @Autowired
    private SessionRecordingRepository sessionRecordingRepository;

    @Autowired
    private SessionTranscriptionRepository sessionTranscriptionRepository;

    @Autowired
    private SessionUtteranceRepository sessionUtteranceRepository;

    // 회의 → 세션 → 녹음 → 대화기록까지 한 줄로 세운다. 조인 대상이 4개라 이게 다 있어야 조회가 돈다.
    private Long completedTranscription(Long meetingId, String topic, Instant recordedAt) {
        Session session = sessionRepository.save(Session.create(meetingId, topic, 20, List.of("목표")));
        SessionRecording recording = SessionRecording.start(session.getId(), "eg-" + topic);
        recording.complete("recordings/" + topic + ".mp4", recordedAt, recordedAt.plusSeconds(600));
        sessionRecordingRepository.save(recording);

        SessionTranscription transcription =
                sessionTranscriptionRepository.save(SessionTranscription.register(recording.getId()));
        transcription.start(Instant.now(), Duration.ofMinutes(15));
        transcription.complete();
        return transcription.getId();
    }

    // 아직 변환이 끝나지 않은(선점만 된) 대화기록.
    private Long runningTranscription(Long meetingId, String topic, Instant recordedAt) {
        Session session = sessionRepository.save(Session.create(meetingId, topic, 20, List.of("목표")));
        SessionRecording recording = SessionRecording.start(session.getId(), "eg-" + topic);
        recording.complete("recordings/" + topic + ".mp4", recordedAt, recordedAt.plusSeconds(600));
        sessionRecordingRepository.save(recording);

        SessionTranscription transcription =
                sessionTranscriptionRepository.save(SessionTranscription.register(recording.getId()));
        transcription.start(Instant.now(), Duration.ofMinutes(15));
        return transcription.getId();
    }

    @Test
    @DisplayName("회의의 모든 세션 발화를 말한 시각 순으로 모아 준다")
    void 회의별_발화_시각순_조회() {
        Long first = completedTranscription(10L, "세션1", BASE);
        Long second = completedTranscription(10L, "세션2", BASE.plusSeconds(900));
        // 나중 세션을 먼저 저장해, 정렬이 저장 순서가 아니라 spokenAt 을 따르는지 본다.
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(second, BASE.plusSeconds(900), BASE.plusSeconds(904), "두 번째 세션 발화"),
                SessionUtterance.of(first, BASE, BASE.plusSeconds(4), "첫 발화"),
                SessionUtterance.of(first, BASE.plusSeconds(5), BASE.plusSeconds(9), "두 번째 발화")));

        List<SessionUtterance> found = sessionUtteranceRepository.findByMeetingIdOrderBySpokenAt(10L);

        assertThat(found)
                .extracting(SessionUtterance::getText)
                .containsExactly("첫 발화", "두 번째 발화", "두 번째 세션 발화");
    }

    @Test
    @DisplayName("변환이 끝나지 않은 대화기록의 발화는 섞이지 않는다")
    void 미완료_대화기록_제외() {
        Long completed = completedTranscription(10L, "세션1", BASE);
        Long running = runningTranscription(10L, "세션2", BASE.plusSeconds(900));
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(completed, BASE, BASE.plusSeconds(4), "끝난 세션 발화"),
                SessionUtterance.of(running, BASE.plusSeconds(900), BASE.plusSeconds(904), "변환 중 세션 발화")));

        List<SessionUtterance> found = sessionUtteranceRepository.findByMeetingIdOrderBySpokenAt(10L);

        assertThat(found)
                .extracting(SessionUtterance::getText)
                .containsExactly("끝난 세션 발화");
    }

    @Test
    @DisplayName("다른 회의의 발화는 딸려오지 않는다")
    void 다른_회의_제외() {
        Long mine = completedTranscription(10L, "내 세션", BASE);
        Long other = completedTranscription(11L, "남의 세션", BASE);
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(mine, BASE, BASE.plusSeconds(4), "내 발화"),
                SessionUtterance.of(other, BASE, BASE.plusSeconds(4), "남의 발화")));

        List<SessionUtterance> found = sessionUtteranceRepository.findByMeetingIdOrderBySpokenAt(10L);

        assertThat(found)
                .extracting(SessionUtterance::getText)
                .containsExactly("내 발화");
    }

    @Test
    @DisplayName("발화가 하나도 없으면 빈 목록")
    void 발화_없음() {
        completedTranscription(10L, "세션1", BASE);

        assertThat(sessionUtteranceRepository.findByMeetingIdOrderBySpokenAt(10L)).isEmpty();
    }
}
