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

import com.ssafy.secome.notification.application.SendPushCommand;
import com.ssafy.secome.notification.application.SendPushService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectReader;
import com.ssafy.secome.timeline.domain.EntryKind;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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
    @Mock private ProjectMembershipReader projectMembershipReader;
    @Mock private TimelineGenerationService timelineGenerationService;
    @Mock private SendPushService sendPushService;

    @InjectMocks private TimelineGenerationScheduler timelineGenerationScheduler;

    @Captor private ArgumentCaptor<TimelinePeriod> periodCaptor;
    @Captor private ArgumentCaptor<SendPushCommand> pushCaptor;

    // --- 무엇을 도는가 ---------------------------------------------------------

    @Test
    @DisplayName("지난 구간을 만든다 — 이번 주는 아직 안 끝나서 요약할 것이 다 모이지 않았다")
    void 지난_구간을_만든다() {
        when(projectReader.allIds()).thenReturn(List.of(1L));

        timelineGenerationScheduler.run();

        verify(timelineGenerationService).generate(eq(1L), periodCaptor.capture(), any());
        // 어느 월요일에 돌든 "직전 월요일" 이라는 관계는 같다.
        assertThat(periodCaptor.getValue())
                .isEqualTo(TimelinePeriod.containing(Instant.now()).previous());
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
    @DisplayName("프로젝트가 없으면 아무것도 부르지 않는다")
    void 프로젝트가_없으면_조용하다() {
        when(projectReader.allIds()).thenReturn(List.of());

        assertThatCode(() -> timelineGenerationScheduler.run()).doesNotThrowAnyException();

        verify(timelineGenerationService, never()).generate(anyLong(), any(), any());
    }

    // --- 실패 격리 — MeetingNotificationScheduler 가 놓친 것 ----------------------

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
    @DisplayName("알림이 못 가도 생성을 실패로 만들지 않는다 — 항목은 이미 저장돼 화면에서 볼 수 있다")
    void 알림_실패가_배치를_멈추지_않는다() {
        when(projectReader.allIds()).thenReturn(List.of(1L, 2L));
        when(timelineGenerationService.generate(anyLong(), any(), any()))
                .thenReturn(Optional.of(result()));
        when(projectMembershipReader.memberIds(anyLong())).thenReturn(List.of(10L));
        doThrow(new IllegalStateException("푸시 게이트웨이 장애")).when(sendPushService).send(any());

        assertThatCode(() -> timelineGenerationScheduler.run()).doesNotThrowAnyException();

        verify(timelineGenerationService).generate(eq(2L), any(), any());
    }

    // --- 알림 ------------------------------------------------------------------

    @Test
    @DisplayName("알림 본문에 요약 숫자가 들어간다 — 연혁을 열지 않아도 지난 주가 전달돼야 한다")
    void 알림에_숫자를_담는다() {
        when(projectReader.allIds()).thenReturn(List.of(1L));
        when(timelineGenerationService.generate(anyLong(), any(), any()))
                .thenReturn(Optional.of(result()));
        when(projectMembershipReader.memberIds(1L)).thenReturn(List.of(10L, 11L));

        timelineGenerationScheduler.run();

        verify(sendPushService).send(pushCaptor.capture());
        SendPushCommand sent = pushCaptor.getValue();
        assertThat(sent.memberIds()).containsExactly(10L, 11L);
        // 0 인 항목(해결)은 빠진다 — 화면의 숫자 줄과 같은 규칙이다.
        assertThat(sent.body()).isEqualTo("반품 30일 확대 · 결정 8 · 문서 4 · 미결 2 · 회의 1");
        assertThat(sent.url()).isEqualTo("/projects/1/timeline?week=2026-08-03");
    }

    @Test
    @DisplayName("건너뛴 프로젝트에는 알림을 보내지 않는다")
    void 건너뛰면_알리지_않는다() {
        when(projectReader.allIds()).thenReturn(List.of(1L));
        when(timelineGenerationService.generate(anyLong(), any(), any())).thenReturn(Optional.empty());

        timelineGenerationScheduler.run();

        verify(sendPushService, never()).send(any());
    }

    @Test
    @DisplayName("멤버가 없으면 보내지 않는다")
    void 멤버가_없으면_알리지_않는다() {
        when(projectReader.allIds()).thenReturn(List.of(1L));
        when(timelineGenerationService.generate(anyLong(), any(), any()))
                .thenReturn(Optional.of(result()));
        when(projectMembershipReader.memberIds(1L)).thenReturn(List.of());

        timelineGenerationScheduler.run();

        verify(sendPushService, never()).send(any());
    }

    private static TimelineEntryResult result() {
        return new TimelineEntryResult(
                LocalDate.of(2026, 8, 3), EntryKind.ACTUAL, "반품 30일 확대",
                1, 8, 4, 2, 0, Instant.parse("2026-08-10T00:05:00Z"), "{}", "{}");
    }
}
