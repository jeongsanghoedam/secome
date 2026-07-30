package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.meeting.domain.RecordingStatus;
import com.ssafy.secome.meeting.domain.SessionRecording;
import com.ssafy.secome.meeting.domain.SessionRecordingRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FinishSessionRecordingServiceTest {

    private static final Long SESSION_ID = 100L;
    private static final String EGRESS_ID = "EG_abc";
    private static final String OBJECT_KEY = "meetings/10/sessions/100.ogg";
    private static final Instant STARTED_AT = Instant.parse("2026-07-29T10:00:00Z");
    private static final Instant ENDED_AT = Instant.parse("2026-07-29T10:12:34Z");

    @Mock
    private SessionRecordingRepository sessionRecordingRepository;

    @InjectMocks
    private FinishSessionRecordingService finishSessionRecordingService;

    private RecordingFinished completed() {
        return RecordingFinished.completed(EGRESS_ID, OBJECT_KEY, STARTED_AT, ENDED_AT);
    }

    @Test
    @DisplayName("완료 소식을 받으면 파일 위치와 실제 녹음 구간을 함께 확정한다")
    void 완료를_확정한다() {
        SessionRecording recording = SessionRecording.start(SESSION_ID, EGRESS_ID);
        when(sessionRecordingRepository.findByEgressId(EGRESS_ID)).thenReturn(Optional.of(recording));

        finishSessionRecordingService.apply(completed());

        assertThat(recording.getStatus()).isEqualTo(RecordingStatus.COMPLETED);
        assertThat(recording.getObjectKey()).isEqualTo(OBJECT_KEY);
        assertThat(recording.getStartedAt()).isEqualTo(STARTED_AT);
        verify(sessionRecordingRepository).save(recording);
    }

    @Test
    @DisplayName("실패 소식을 받으면 녹음을 실패로 확정한다")
    void 실패를_확정한다() {
        SessionRecording recording = SessionRecording.start(SESSION_ID, EGRESS_ID);
        when(sessionRecordingRepository.findByEgressId(EGRESS_ID)).thenReturn(Optional.of(recording));

        finishSessionRecordingService.apply(RecordingFinished.failed(EGRESS_ID));

        assertThat(recording.getStatus()).isEqualTo(RecordingStatus.FAILED);
        verify(sessionRecordingRepository).save(recording);
    }

    @Test
    @DisplayName("모르는 녹음의 소식은 오류가 아니다 — 조용히 넘긴다")
    void 모르는_녹음은_넘긴다() {
        when(sessionRecordingRepository.findByEgressId(EGRESS_ID)).thenReturn(Optional.empty());

        assertThatNoException().isThrownBy(() -> finishSessionRecordingService.apply(completed()));

        verify(sessionRecordingRepository, never()).save(any());
    }

    @Test
    @DisplayName("같은 소식이 두 번 와도 결과가 바뀌지 않고 예외도 나지 않는다")
    void 중복_소식은_결과를_바꾸지_않는다() {
        SessionRecording recording = SessionRecording.start(SESSION_ID, EGRESS_ID);
        recording.complete(OBJECT_KEY, STARTED_AT, ENDED_AT);
        when(sessionRecordingRepository.findByEgressId(EGRESS_ID)).thenReturn(Optional.of(recording));

        // 두 번째 소식이 실패라도 이미 확정된 결과를 뒤집지 않는다.
        assertThatNoException()
                .isThrownBy(() -> finishSessionRecordingService.apply(RecordingFinished.failed(EGRESS_ID)));

        assertThat(recording.getStatus()).isEqualTo(RecordingStatus.COMPLETED);
        verify(sessionRecordingRepository, never()).save(any());
    }
}
