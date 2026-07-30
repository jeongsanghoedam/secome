package com.ssafy.secome.meeting.application;

import com.ssafy.secome.ai.application.TranscribedUtterance;
import com.ssafy.secome.meeting.domain.SessionRecording;
import com.ssafy.secome.meeting.domain.SessionRecordingRepository;
import com.ssafy.secome.meeting.domain.SessionTranscription;
import com.ssafy.secome.meeting.domain.SessionTranscriptionRepository;
import com.ssafy.secome.meeting.domain.SessionUtterance;
import com.ssafy.secome.meeting.domain.SessionUtteranceRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 변환 대기열. 상태를 DB 에 남기는 짧은 트랜잭션만 모아 둔다.
 *
 * <p>STT 호출은 분 단위라 트랜잭션 안에 둘 수 없다 — 커넥션 풀이 마르고, Postgres 에서는 오래
 * 열린 트랜잭션이 vacuum 기준선을 붙잡아 DB 전체의 죽은 튜플이 회수되지 않는다. 그래서
 * <b>선점 → (트랜잭션 밖) 호출 → 저장</b> 세 도막으로 나눈다.
 *
 * <p>이 클래스를 {@link SessionTranscriptionScheduler} 와 나눈 것은 그래서다. 같은 빈 안에서
 * 자기 메서드를 부르면 프록시를 타지 않아 {@code @Transactional} 이 걸리지 않는다 — 세 도막이
 * 실제로 나뉘려면 부르는 쪽이 다른 빈이어야 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionTranscriptionQueue {

    /** 한 주기에 손대는 최대 건수. 밀려 있어도 루프가 끝없이 길어지지 않게 한다. */
    private static final int BATCH_SIZE = 10;

    /** 선점해 놓고 이만큼 소식이 없으면 버려진 것으로 보고 되찾는다. STT 최악 420초의 두 배 여유. */
    private static final Duration ABANDONED_AFTER = Duration.ofMinutes(15);

    /** 서버 오류·타임아웃을 이만큼 시도하고도 안 되면 확정한다. */
    private static final int MAX_ATTEMPTS = 5;

    private final SessionRecordingRepository sessionRecordingRepository;
    private final SessionTranscriptionRepository sessionTranscriptionRepository;
    private final SessionUtteranceRepository sessionUtteranceRepository;

    /**
     * 파일이 준비됐는데 대기열에 없는 녹음을 올린다.
     *
     * <p>일감을 웹훅이 선언하지 않고 여기서 <b>상태로부터 파생</b>시키므로, 녹음이 어떤 경로로
     * 완료됐든 결국 집힌다.
     *
     * @return 새로 올린 건수
     */
    @Transactional
    public int register() {
        List<Long> recordingIds =
                sessionRecordingRepository.findTranscribableWithoutTranscription(PageRequest.of(0, BATCH_SIZE));
        recordingIds.forEach(recordingId ->
                sessionTranscriptionRepository.save(SessionTranscription.register(recordingId)));
        return recordingIds.size();
    }

    /** 지금 집어갈 수 있는 것들. 오래 기다린 순서다. */
    @Transactional(readOnly = true)
    public List<Long> pickableIds() {
        Instant now = Instant.now();
        return sessionTranscriptionRepository.findUnfinished(PageRequest.of(0, BATCH_SIZE)).stream()
                .filter(transcription -> transcription.isPickable(now, ABANDONED_AFTER))
                .map(SessionTranscription::getId)
                .toList();
    }

    /**
     * 선점하고 변환할 파일의 위치를 알려준다.
     *
     * @return 비어 있으면 그 사이 다른 곳이 집었거나 상태가 바뀐 것이다. 오류가 아니다.
     */
    @Transactional
    public Optional<String> pickUp(Long transcriptionId) {
        Optional<SessionTranscription> found = sessionTranscriptionRepository.findById(transcriptionId);
        if (found.isEmpty()) {
            return Optional.empty();
        }

        SessionTranscription transcription = found.get();
        Instant now = Instant.now();
        if (!transcription.isPickable(now, ABANDONED_AFTER)) {
            return Optional.empty();
        }
        transcription.start(now, ABANDONED_AFTER);
        return Optional.of(recordingOf(transcription).getObjectKey());
    }

    /**
     * 발화를 절대 시각으로 바꿔 저장하고 변환을 끝낸다.
     *
     * <p>이전 시도의 발화를 먼저 지운다. 그러지 않으면 재시도가 성공했을 때 같은 대화가 두 벌
     * 쌓인다.
     */
    @Transactional
    public void complete(Long transcriptionId, List<TranscribedUtterance> utterances) {
        SessionTranscription transcription = transcriptionOf(transcriptionId);
        SessionRecording recording = recordingOf(transcription);

        sessionUtteranceRepository.deleteByTranscriptionId(transcriptionId);
        sessionUtteranceRepository.saveAll(utterances.stream()
                // 내용 없는 발화는 버린다. 하나 때문에 세션 전체 저장이 깨질 이유가 없다.
                .filter(utterance -> utterance.text() != null && !utterance.text().isBlank())
                .map(utterance -> SessionUtterance.of(
                        transcriptionId,
                        recording.timeAt(utterance.startSeconds()),
                        recording.timeAt(utterance.endSeconds()),
                        utterance.text()))
                .toList());
        transcription.complete();
    }

    /** 서버 오류·타임아웃처럼 다음번엔 될 수도 있는 실패. 상한을 넘으면 그 자리에서 확정된다. */
    @Transactional
    public void retryLater(Long transcriptionId, String reason) {
        transcriptionOf(transcriptionId).retryLater(reason, MAX_ATTEMPTS);
    }

    /** 다시 불러도 결과가 같은 실패. 재시도하지 않는다. */
    @Transactional
    public void giveUp(Long transcriptionId, String reason) {
        transcriptionOf(transcriptionId).giveUp(reason);
    }

    private SessionTranscription transcriptionOf(Long transcriptionId) {
        return sessionTranscriptionRepository.findById(transcriptionId)
                .orElseThrow(() -> new IllegalStateException("대화기록이 사라졌습니다: " + transcriptionId));
    }

    private SessionRecording recordingOf(SessionTranscription transcription) {
        return sessionRecordingRepository.findById(transcription.getRecordingId())
                .orElseThrow(() -> new IllegalStateException(
                        "대화기록이 가리키는 녹음이 없습니다: " + transcription.getRecordingId()));
    }
}
