package com.ssafy.secome.timeline.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.project.application.ProjectReader;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TimelineGenerationSchedulerTest {

    @Mock private ProjectReader projectReader;
    @Mock private TimelineGenerationService timelineGenerationService;

    @InjectMocks private TimelineGenerationScheduler timelineGenerationScheduler;

    @Captor private ArgumentCaptor<TimelinePeriod> periodCaptor;

    @Test
    @DisplayName("지난 구간을 만든다 — 이번 주는 아직 안 끝나서 요약할 것이 다 모이지 않았다")
    void 지난_구간을_만든다() {
        when(projectReader.allIds()).thenReturn(List.of(1L));

        timelineGenerationScheduler.run();

        verify(timelineGenerationService).generate(eq(1L), periodCaptor.capture(), any());
        // 이 테스트는 실제 시각으로 돈다 — 어느 월요일에 돌든 "직전 월요일" 이라는 관계는 같다.
        TimelinePeriod expected = TimelinePeriod.containing(Instant.now()).previous();
        assertThat(periodCaptor.getValue()).isEqualTo(expected);
        assertThat(periodCaptor.getValue().start().getDayOfWeek())
                .isEqualTo(LocalDate.of(2026, 8, 3).getDayOfWeek());
    }

    @Test
    @DisplayName("프로젝트마다 한 번씩 돈다")
    void 프로젝트마다_돈다() {
        when(projectReader.allIds()).thenReturn(List.of(1L, 2L, 3L));

        timelineGenerationScheduler.run();

        verify(timelineGenerationService).generate(eq(1L), any(), any());
        verify(timelineGenerationService).generate(eq(2L), any(), any());
        verify(timelineGenerationService).generate(eq(3L), any(), any());
    }

    @Test
    @DisplayName("한 프로젝트가 터져도 뒤쪽 프로젝트를 계속 돈다 — 다시 도는 것은 다음 주 월요일이다")
    void 하나가_터져도_나머지를_돈다() {
        when(projectReader.allIds()).thenReturn(List.of(1L, 2L, 3L));
        when(timelineGenerationService.generate(eq(2L), any(), any()))
                .thenThrow(new IllegalStateException("AI 서버 장애"));

        assertThatCode(() -> timelineGenerationScheduler.run()).doesNotThrowAnyException();

        verify(timelineGenerationService).generate(eq(1L), any(), any());
        verify(timelineGenerationService).generate(eq(3L), any(), any());
    }

    @Test
    @DisplayName("프로젝트가 없으면 아무것도 부르지 않는다")
    void 프로젝트가_없으면_조용하다() {
        when(projectReader.allIds()).thenReturn(List.of());

        assertThatCode(() -> timelineGenerationScheduler.run()).doesNotThrowAnyException();

        verify(timelineGenerationService, org.mockito.Mockito.never())
                .generate(anyLong(), any(), any());
    }
}
