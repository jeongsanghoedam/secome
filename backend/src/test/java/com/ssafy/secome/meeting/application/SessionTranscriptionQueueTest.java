package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.ssafy.secome.ai.application.TranscribedUtterance;
import com.ssafy.secome.meeting.domain.SessionRecording;
import com.ssafy.secome.meeting.domain.SessionRecordingRepository;
import com.ssafy.secome.meeting.domain.SessionTranscription;
import com.ssafy.secome.meeting.domain.SessionTranscriptionRepository;
import com.ssafy.secome.meeting.domain.SessionUtterance;
import com.ssafy.secome.meeting.domain.SessionUtteranceRepository;
import com.ssafy.secome.meeting.domain.TranscriptionStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SessionTranscriptionQueueTest {

    private static final Long TRANSCRIPTION_ID = 100L;
    private static final Long RECORDING_ID = 10L;

    // LiveKit 이 알려준 실제 녹음 시작 시각. 우리가 요청한 시각이 아니다.
    private static final Instant RECORDED_FROM = Instant.parse("2026-07-30T01:00:00Z");
    private static final Instant RECORDED_TO = Instant.parse("2026-07-30T01:20:00Z");

    @Mock
    private SessionRecordingRepository sessionRecordingRepository;

    @Mock
    private SessionTranscriptionRepository sessionTranscriptionRepository;

    @Mock
    private SessionUtteranceRepository sessionUtteranceRepository;

    @InjectMocks
    private SessionTranscriptionQueue queue;

    @Captor
    private ArgumentCaptor<List<SessionUtterance>> savedUtterances;

    private SessionRecording completedRecording() {
        SessionRecording recording = SessionRecording.start(1L, "EG_abc");
        recording.complete("meetings/1/sessions/1.ogg", RECORDED_FROM, RECORDED_TO);
        return recording;
    }

    private SessionTranscription runningTranscription() {
        SessionTranscription transcription = SessionTranscription.register(RECORDING_ID);
        transcription.start(Instant.now(), Duration.ofMinutes(15));
        ReflectionTestUtils.setField(transcription, "id", TRANSCRIPTION_ID);
        return transcription;
    }

    private void givenRunning() {
        given(sessionTranscriptionRepository.findById(TRANSCRIPTION_ID))
                .willReturn(Optional.of(runningTranscription()));
        given(sessionRecordingRepository.findById(RECORDING_ID))
                .willReturn(Optional.of(completedRecording()));
    }

    @Test
    @DisplayName("발화를 실제 녹음 시작 시각 기준의 절대 시각으로 바꿔 저장한다")
    void 절대_시각으로_환산한다() {
        givenRunning();

        queue.complete(TRANSCRIPTION_ID, List.of(
                new TranscribedUtterance(0.0, 4.2, "지난주 배포 얘기부터 하죠."),
                new TranscribedUtterance(4.9, 11.35, "로그인 쪽에서 500 이 났었습니다.")));

        then(sessionUtteranceRepository).should().saveAll(savedUtterances.capture());
        assertThat(savedUtterances.getValue())
                .extracting(SessionUtterance::getSpokenAt, SessionUtterance::getEndedAt)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(
                                RECORDED_FROM, RECORDED_FROM.plusMillis(4200)),
                        org.assertj.core.groups.Tuple.tuple(
                                RECORDED_FROM.plusMillis(4900), RECORDED_FROM.plusMillis(11350)));
    }

    @Test
    @DisplayName("저장하기 전에 이전 시도의 발화를 지운다")
    void 재시도해도_두_벌_쌓이지_않는다() {
        givenRunning();

        queue.complete(TRANSCRIPTION_ID, List.of(new TranscribedUtterance(0.0, 1.0, "네.")));

        InOrder inOrder = Mockito.inOrder(sessionUtteranceRepository);
        inOrder.verify(sessionUtteranceRepository).deleteByTranscriptionId(TRANSCRIPTION_ID);
        inOrder.verify(sessionUtteranceRepository).saveAll(any());
    }

    @Test
    @DisplayName("내용 없는 발화는 버리고 나머지는 저장한다")
    void 빈_발화는_버린다() {
        givenRunning();

        queue.complete(TRANSCRIPTION_ID, List.of(
                new TranscribedUtterance(0.0, 1.0, "   "),
                new TranscribedUtterance(1.0, 2.0, null),
                new TranscribedUtterance(2.0, 3.0, "들립니다.")));

        then(sessionUtteranceRepository).should().saveAll(savedUtterances.capture());
        assertThat(savedUtterances.getValue())
                .extracting(SessionUtterance::getText)
                .containsExactly("들립니다.");
    }

    @Test
    @DisplayName("아무도 말하지 않은 세션도 정상으로 끝난다")
    void 발화가_없어도_완료된다() {
        SessionTranscription transcription = runningTranscription();
        given(sessionTranscriptionRepository.findById(TRANSCRIPTION_ID)).willReturn(Optional.of(transcription));
        given(sessionRecordingRepository.findById(RECORDING_ID)).willReturn(Optional.of(completedRecording()));

        queue.complete(TRANSCRIPTION_ID, List.of());

        assertThat(transcription.getStatus()).isEqualTo(TranscriptionStatus.COMPLETED);
    }

    @Test
    @DisplayName("파일이 준비됐는데 대기열에 없는 녹음을 올린다")
    void 상태에서_일감을_파생시킨다() {
        given(sessionRecordingRepository.findTranscribableWithoutTranscription(any(Pageable.class)))
                .willReturn(List.of(10L, 11L));

        int registered = queue.register();

        assertThat(registered).isEqualTo(2);
        then(sessionTranscriptionRepository).should(Mockito.times(2)).save(any(SessionTranscription.class));
    }

    @Test
    @DisplayName("이미 끝난 것은 선점하지 않는다")
    void 끝난_것은_선점하지_않는다() {
        SessionTranscription transcription = runningTranscription();
        transcription.complete();
        given(sessionTranscriptionRepository.findById(TRANSCRIPTION_ID)).willReturn(Optional.of(transcription));

        assertThat(queue.pickUp(TRANSCRIPTION_ID)).isEmpty();
        then(sessionRecordingRepository).should(Mockito.never()).findById(any());
    }
}
