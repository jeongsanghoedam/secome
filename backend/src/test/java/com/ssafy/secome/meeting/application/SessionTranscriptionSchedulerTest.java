package com.ssafy.secome.meeting.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;

import com.ssafy.secome.ai.application.AudioNotTranscribableException;
import com.ssafy.secome.ai.application.SessionTranscribeService;
import com.ssafy.secome.ai.application.TranscribedUtterance;
import com.ssafy.secome.ai.application.TranscriptionTemporarilyUnavailableException;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SessionTranscriptionSchedulerTest {

    private static final URI AUDIO_URL = URI.create("https://storage/secome-recordings/a.ogg?sig");

    @Mock
    private SessionTranscriptionQueue queue;

    @Mock
    private RecordingFileLocator recordingFileLocator;

    @Mock
    private SessionTranscribeService sessionTranscribeService;

    @InjectMocks
    private SessionTranscriptionScheduler scheduler;

    private void oneWaiting(Long transcriptionId) {
        given(queue.pickableIds()).willReturn(List.of(transcriptionId));
        given(queue.pickUp(transcriptionId)).willReturn(Optional.of("meetings/1/sessions/1.ogg"));
        given(recordingFileLocator.temporaryUrl(anyString())).willReturn(AUDIO_URL);
    }

    @Test
    @DisplayName("일감이 없으면 아무 데도 부르지 않는다")
    void 일감이_없으면_조용하다() {
        given(queue.register()).willReturn(0);
        given(queue.pickableIds()).willReturn(List.of());

        scheduler.run();

        then(recordingFileLocator).shouldHaveNoInteractions();
        then(sessionTranscribeService).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("선점하지 못하면 변환을 부르지 않는다")
    void 선점하지_못하면_변환하지_않는다() {
        given(queue.register()).willReturn(0);
        given(queue.pickableIds()).willReturn(List.of(1L));
        // 그 사이 다른 곳이 집었거나 상태가 바뀐 경우다. 오류가 아니다.
        given(queue.pickUp(1L)).willReturn(Optional.empty());

        scheduler.run();

        then(sessionTranscribeService).shouldHaveNoInteractions();
        then(queue).should(never()).retryLater(anyLong(), anyString());
    }

    @Test
    @DisplayName("변환에 성공하면 발화를 저장한다")
    void 성공하면_저장한다() {
        given(queue.register()).willReturn(0);
        oneWaiting(1L);
        List<TranscribedUtterance> utterances =
                List.of(new TranscribedUtterance(0.0, 4.2, "지난주 배포 얘기부터 하죠."));
        given(sessionTranscribeService.transcribe(AUDIO_URL)).willReturn(utterances);

        scheduler.run();

        then(queue).should().complete(1L, utterances);
    }

    @Test
    @DisplayName("다시 해도 같은 실패는 재시도하지 않는다")
    void 영구_실패는_확정한다() {
        given(queue.register()).willReturn(0);
        oneWaiting(1L);
        given(sessionTranscribeService.transcribe(AUDIO_URL))
                .willThrow(new AudioNotTranscribableException("파일이 너무 큽니다", new RuntimeException()));

        scheduler.run();

        // 구분하지 않으면 25MB 초과 파일을 상한까지 다시 내려받아 올린다.
        then(queue).should().giveUp(eq(1L), anyString());
        then(queue).should(never()).retryLater(anyLong(), anyString());
    }

    @Test
    @DisplayName("일시적 실패는 다시 시도하도록 남긴다")
    void 일시적_실패는_재시도한다() {
        given(queue.register()).willReturn(0);
        oneWaiting(1L);
        given(sessionTranscribeService.transcribe(AUDIO_URL))
                .willThrow(new TranscriptionTemporarilyUnavailableException("503", new RuntimeException()));

        scheduler.run();

        then(queue).should().retryLater(eq(1L), anyString());
        then(queue).should(never()).giveUp(anyLong(), anyString());
    }

    @Test
    @DisplayName("한 건이 터져도 뒤의 건을 계속 처리한다")
    void 한_건의_실패를_가둔다() {
        given(queue.register()).willReturn(0);
        given(queue.pickableIds()).willReturn(List.of(1L, 2L));
        willThrow(new RuntimeException("DB 연결 끊김")).given(queue).pickUp(1L);
        given(queue.pickUp(2L)).willReturn(Optional.of("meetings/1/sessions/2.ogg"));
        given(recordingFileLocator.temporaryUrl(anyString())).willReturn(AUDIO_URL);
        given(sessionTranscribeService.transcribe(AUDIO_URL)).willReturn(List.of());

        scheduler.run();

        // 루프가 끝나면 뒤가 전부 누락되고, 기록도 안 남아 다음 주기에 또 같은 자리에서 터진다.
        then(queue).should().complete(eq(2L), any());
    }

    @Test
    @DisplayName("실패를 기록하다 또 실패해도 뒤의 건을 계속 처리한다")
    void 실패_기록의_실패까지_가둔다() {
        given(queue.register()).willReturn(0);
        given(queue.pickableIds()).willReturn(List.of(1L, 2L));
        given(queue.pickUp(1L)).willReturn(Optional.of("meetings/1/sessions/1.ogg"));
        given(queue.pickUp(2L)).willReturn(Optional.of("meetings/1/sessions/2.ogg"));
        given(recordingFileLocator.temporaryUrl(anyString())).willReturn(AUDIO_URL);
        given(sessionTranscribeService.transcribe(AUDIO_URL))
                .willThrow(new TranscriptionTemporarilyUnavailableException("503", new RuntimeException()))
                .willReturn(List.of());
        willThrow(new RuntimeException("기록 실패")).given(queue).retryLater(eq(1L), anyString());

        scheduler.run();

        then(queue).should().complete(eq(2L), any());
    }

    @Test
    @DisplayName("등록이 막혀도 이미 대기열에 있는 것은 처리한다")
    void 등록_실패가_처리를_막지_않는다() {
        willThrow(new RuntimeException("등록 실패")).given(queue).register();
        oneWaiting(1L);
        given(sessionTranscribeService.transcribe(AUDIO_URL)).willReturn(List.of());

        scheduler.run();

        then(queue).should().complete(eq(1L), any());
    }
}
