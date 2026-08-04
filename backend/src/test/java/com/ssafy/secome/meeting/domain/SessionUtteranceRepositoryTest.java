package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;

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

    /** 조인 대상이 4개라 세션과 대화기록 ID 를 둘 다 들고 있어야 조회를 검증할 수 있다. */
    private record Prepared(Long sessionId, Long transcriptionId) {}

    // 회의 → 세션 → 녹음 → 대화기록까지 한 줄로 세운다. 이게 다 있어야 조회가 돈다.
    private Prepared completedTranscription(Long meetingId, String topic, Instant recordedAt) {
        Prepared prepared = runningTranscription(meetingId, topic, recordedAt);
        sessionTranscriptionRepository.findById(prepared.transcriptionId()).orElseThrow().complete();
        return prepared;
    }

    // 아직 변환이 끝나지 않은(선점만 된) 대화기록.
    private Prepared runningTranscription(Long meetingId, String topic, Instant recordedAt) {
        Session session = sessionRepository.save(Session.create(meetingId, topic, 20, List.of("목표")));
        SessionRecording recording = SessionRecording.start(session.getId(), "eg-" + topic);
        recording.complete("recordings/" + topic + ".mp4", recordedAt, recordedAt.plusSeconds(600));
        sessionRecordingRepository.save(recording);

        SessionTranscription transcription =
                sessionTranscriptionRepository.save(SessionTranscription.register(recording.getId()));
        transcription.start(Instant.now(), Duration.ofMinutes(15));
        return new Prepared(session.getId(), transcription.getId());
    }

    private List<MeetingUtterance> page(Long meetingId, Long sessionId, MeetingUtterance cursor, int size) {
        return sessionUtteranceRepository.findPageByMeetingId(
                meetingId,
                sessionId,
                cursor == null ? null : cursor.spokenAt(),
                cursor == null ? null : cursor.id(),
                PageRequest.of(0, size));
    }

    @Test
    @DisplayName("회의의 모든 세션 발화를 말한 시각 순으로 모아 준다")
    void 회의별_발화_시각순_조회() {
        Long first = completedTranscription(10L, "세션1", BASE).transcriptionId();
        Long second = completedTranscription(10L, "세션2", BASE.plusSeconds(900)).transcriptionId();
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
        Long completed = completedTranscription(10L, "세션1", BASE).transcriptionId();
        Long running = runningTranscription(10L, "세션2", BASE.plusSeconds(900)).transcriptionId();
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(completed, BASE, BASE.plusSeconds(4), "끝난 세션 발화"),
                SessionUtterance.of(running, BASE.plusSeconds(900), BASE.plusSeconds(904), "변환 중 세션 발화")));

        assertThat(sessionUtteranceRepository.findByMeetingIdOrderBySpokenAt(10L))
                .extracting(SessionUtterance::getText)
                .containsExactly("끝난 세션 발화");
        assertThat(page(10L, null, null, 100))
                .extracting(MeetingUtterance::text)
                .containsExactly("끝난 세션 발화");
    }

    @Test
    @DisplayName("다른 회의의 발화는 딸려오지 않는다")
    void 다른_회의_제외() {
        Long mine = completedTranscription(10L, "내 세션", BASE).transcriptionId();
        Long other = completedTranscription(11L, "남의 세션", BASE).transcriptionId();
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
        assertThat(page(10L, null, null, 100)).isEmpty();
    }

    @Test
    @DisplayName("발화마다 어느 안건에서 나왔는지를 함께 준다")
    void 안건_함께_조회() {
        Prepared first = completedTranscription(10L, "세션1", BASE);
        Prepared second = completedTranscription(10L, "세션2", BASE.plusSeconds(900));
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(first.transcriptionId(), BASE, BASE.plusSeconds(4), "1번 안건 발화"),
                SessionUtterance.of(
                        second.transcriptionId(), BASE.plusSeconds(900), BASE.plusSeconds(904), "2번 안건 발화")));

        assertThat(page(10L, null, null, 100))
                .extracting(MeetingUtterance::sessionId)
                .containsExactly(first.sessionId(), second.sessionId());
    }

    @Test
    @DisplayName("안건을 지정하면 그 구간 발화만 준다")
    void 안건_필터() {
        Prepared first = completedTranscription(10L, "세션1", BASE);
        Prepared second = completedTranscription(10L, "세션2", BASE.plusSeconds(900));
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(first.transcriptionId(), BASE, BASE.plusSeconds(4), "1번 안건 발화"),
                SessionUtterance.of(
                        second.transcriptionId(), BASE.plusSeconds(900), BASE.plusSeconds(904), "2번 안건 발화")));

        assertThat(page(10L, second.sessionId(), null, 100))
                .extracting(MeetingUtterance::text)
                .containsExactly("2번 안건 발화");
    }

    @Test
    @DisplayName("커서 다음 발화부터 준다")
    void 커서_이후() {
        Long transcription = completedTranscription(10L, "세션1", BASE).transcriptionId();
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(transcription, BASE, BASE.plusSeconds(4), "첫째"),
                SessionUtterance.of(transcription, BASE.plusSeconds(5), BASE.plusSeconds(9), "둘째"),
                SessionUtterance.of(transcription, BASE.plusSeconds(10), BASE.plusSeconds(14), "셋째")));

        List<MeetingUtterance> 첫_페이지 = page(10L, null, null, 2);
        assertThat(첫_페이지).extracting(MeetingUtterance::text).containsExactly("첫째", "둘째");

        assertThat(page(10L, null, 첫_페이지.getLast(), 2))
                .extracting(MeetingUtterance::text)
                .containsExactly("셋째");
    }

    @Test
    @DisplayName("같은 시각에 겹친 발화도 페이지 경계에서 새거나 겹치지 않는다")
    void 동시각_발화_경계() {
        Long transcription = completedTranscription(10L, "세션1", BASE).transcriptionId();
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(transcription, BASE, BASE.plusSeconds(4), "동시각 하나"),
                SessionUtterance.of(transcription, BASE, BASE.plusSeconds(4), "동시각 둘"),
                SessionUtterance.of(transcription, BASE, BASE.plusSeconds(4), "동시각 셋")));

        List<MeetingUtterance> 첫_페이지 = page(10L, null, null, 2);
        assertThat(첫_페이지).extracting(MeetingUtterance::text).containsExactly("동시각 하나", "동시각 둘");

        assertThat(page(10L, null, 첫_페이지.getLast(), 2))
                .extracting(MeetingUtterance::text)
                .containsExactly("동시각 셋");
    }

    @Test
    @DisplayName("재변환으로 ID 순서가 시각 순서와 어긋나도 페이지가 새지 않는다")
    void 재변환_후_커서() {
        Prepared first = completedTranscription(10L, "세션1", BASE);
        Long second = completedTranscription(10L, "세션2", BASE.plusSeconds(900)).transcriptionId();
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(first.transcriptionId(), BASE, BASE.plusSeconds(4), "버려질 발화"),
                SessionUtterance.of(second, BASE.plusSeconds(900), BASE.plusSeconds(904), "나중 세션 발화")));

        // 세션1 을 다시 변환한다. 발화를 지우고 다시 넣으므로 앞 세션 발화가 뒤 세션보다 큰 ID 를 받는다.
        sessionUtteranceRepository.deleteByTranscriptionId(first.transcriptionId());
        sessionUtteranceRepository.saveAll(List.of(
                SessionUtterance.of(first.transcriptionId(), BASE, BASE.plusSeconds(4), "다시 변환한 발화")));

        List<MeetingUtterance> 첫_페이지 = page(10L, null, null, 1);
        assertThat(첫_페이지).extracting(MeetingUtterance::text).containsExactly("다시 변환한 발화");
        // ID 만으로 잘랐다면 나중 세션 발화가 더 작은 ID 라서 통째로 건너뛰어진다.
        assertThat(첫_페이지.getFirst().id()).isGreaterThan(page(10L, null, null, 100).getLast().id());

        assertThat(page(10L, null, 첫_페이지.getLast(), 1))
                .extracting(MeetingUtterance::text)
                .containsExactly("나중 세션 발화");
    }
}
