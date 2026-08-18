package com.ssafy.secome.timeline.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.timeline.domain.RegenerationStatus;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import com.ssafy.secome.timeline.domain.TimelineRegenerationJob;
import com.ssafy.secome.timeline.domain.TimelineRegenerationJobRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TimelineRegenerationProcessorTest {

    private static final Long PROJECT = 1L;
    private static final Long MEMBER = 7L;
    private static final TimelinePeriod PERIOD = new TimelinePeriod(LocalDate.of(2026, 8, 3));

    @Mock private TimelineRegenerationJobRepository jobRepository;
    @Mock private TimelineGenerationService timelineGenerationService;

    @InjectMocks private TimelineRegenerationProcessor timelineRegenerationProcessor;

    @Test
    @DisplayName("성공하면 COMPLETED 로 닫는다")
    void 성공하면_완료로_닫는다() {
        TimelineRegenerationJob job = queued();
        when(jobRepository.findById(42L)).thenReturn(Optional.of(job));

        timelineRegenerationProcessor.process(42L);

        verify(timelineGenerationService).regenerate(eq(PROJECT), eq(PERIOD), eq(MEMBER), any());
        assertThat(job.getStatus()).isEqualTo(RegenerationStatus.COMPLETED);
        assertThat(job.getFailureReason()).isNull();
    }

    @Test
    @DisplayName("실패해도 예외를 던지지 않고 사유를 남긴다 — PROCESSING 으로 남으면 그 구간이 영원히 막힌다")
    void 실패하면_사유를_남기고_닫는다() {
        TimelineRegenerationJob job = queued();
        when(jobRepository.findById(42L)).thenReturn(Optional.of(job));
        doThrow(new MinutesNotFoundInPeriodException(PROJECT, PERIOD.start()))
                .when(timelineGenerationService).regenerate(anyLong(), any(), anyLong(), any());

        // 워커 스레드의 예외는 아무도 못 받는다 — 여기서 삼키는 것이 맞다
        assertThatCode(() -> timelineRegenerationProcessor.process(42L)).doesNotThrowAnyException();

        assertThat(job.getStatus()).isEqualTo(RegenerationStatus.FAILED);
        assertThat(job.getFailureReason()).contains("회의록이 없습니다");
    }

    @Test
    @DisplayName("사유가 없는 예외여도 실패로 닫힌다 — 기록하다 또 실패하면 잡이 영원히 돈다")
    void 사유가_없어도_닫힌다() {
        TimelineRegenerationJob job = queued();
        when(jobRepository.findById(42L)).thenReturn(Optional.of(job));
        doThrow(new RuntimeException())
                .when(timelineGenerationService).regenerate(anyLong(), any(), anyLong(), any());

        timelineRegenerationProcessor.process(42L);

        assertThat(job.getStatus()).isEqualTo(RegenerationStatus.FAILED);
        assertThat(job.getFailureReason()).isEqualTo("알 수 없는 오류");
    }

    @Test
    @DisplayName("잡이 없으면 아무것도 하지 않는다")
    void 잡이_없으면_아무것도_안_한다() {
        when(jobRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatCode(() -> timelineRegenerationProcessor.process(99L)).doesNotThrowAnyException();

        verify(timelineGenerationService, never()).regenerate(anyLong(), any(), anyLong(), any());
        verify(jobRepository, never()).save(any());
    }

    private static TimelineRegenerationJob queued() {
        return TimelineRegenerationJob.queue(PROJECT, PERIOD, MEMBER);
    }
}
