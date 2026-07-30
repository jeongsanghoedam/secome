package com.ssafy.secome.meeting.application;

import com.ssafy.secome.ai.application.AudioNotTranscribableException;
import com.ssafy.secome.ai.application.SessionTranscribeService;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 변환을 기동한다. 웹훅은 녹음 상태만 남기고, 일감을 찾아 도는 것은 여기다.
 *
 * <p>웹훅이 즉시 기동하지 않는 이유는 이벤트가 한 번 지나가면 없기 때문이다. 상태를 훑으면
 * 녹음이 어떤 경로로 완료됐든 결국 집히고, 서버가 내려갔다 올라와도 하던 일이 살아남는다
 * (spec/session-transcription.md).
 *
 * <p>변환 하나가 수 분 걸리지만 {@code fixedDelay} 는 실행이 겹치지 않으므로 이 스레드가 오래
 * 블로킹돼도 상관없다. 변환이 직렬로 돌 뿐이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionTranscriptionScheduler {

    private final SessionTranscriptionQueue queue;
    private final RecordingFileLocator recordingFileLocator;
    private final SessionTranscribeService sessionTranscribeService;

    @Scheduled(fixedDelayString = "60000") // fixedDelay: 실행이 겹치지 않는다.
    public void run() {
        int registered = register();
        List<Long> pickable = queue.pickableIds();
        // 일감이 없을 때는 남기지 않는다. 매 틱 찍으면 하루 1,440줄이 아무 정보 없이 쌓인다.
        if (registered == 0 && pickable.isEmpty()) {
            return;
        }

        log.info("세션 변환을 시작합니다. 새로 등록 {}건, 처리 대상 {}건", registered, pickable.size());
        pickable.forEach(this::transcribeOne);
    }

    private int register() {
        try {
            return queue.register();
        } catch (Exception e) {
            // 등록이 막혀도 이미 대기열에 있는 것들은 처리한다.
            log.error("변환 일감을 등록하지 못했습니다.", e);
            return 0;
        }
    }

    /**
     * 한 건을 변환한다. 어떤 실패도 이 메서드 밖으로 나가지 않는다 — 한 건이 루프를 끝내면 뒤가
     * 전부 누락되고, 기록도 남지 않아 다음 주기에 또 같은 자리에서 터진다.
     */
    private void transcribeOne(Long transcriptionId) {
        Optional<String> objectKey;
        try {
            objectKey = queue.pickUp(transcriptionId);
        } catch (Exception e) {
            log.error("변환을 선점하지 못했습니다. transcriptionId={}", transcriptionId, e);
            return;
        }
        if (objectKey.isEmpty()) {
            return;
        }

        try {
            URI audioUrl = recordingFileLocator.temporaryUrl(objectKey.get());
            queue.complete(transcriptionId, sessionTranscribeService.transcribe(audioUrl));
        } catch (AudioNotTranscribableException e) {
            log.warn("변환할 수 없는 오디오입니다. 재시도하지 않습니다. transcriptionId={}", transcriptionId, e);
            record(transcriptionId, () -> queue.giveUp(transcriptionId, e.getMessage()));
        } catch (Exception e) {
            log.warn("세션 변환에 실패했습니다. 다시 시도합니다. transcriptionId={}", transcriptionId, e);
            record(transcriptionId, () -> queue.retryLater(transcriptionId, e.toString()));
        }
    }

    /** 실패를 남기다 또 실패해도 다음 건까지 끌고 가지 않는다. */
    private void record(Long transcriptionId, Runnable recordFailure) {
        try {
            recordFailure.run();
        } catch (Exception e) {
            // 선점이 풀리는 시각이 지나면 다음 주기가 되찾는다. 영구 손실은 아니다.
            log.error("변환 실패를 기록하지 못했습니다. transcriptionId={}", transcriptionId, e);
        }
    }
}
