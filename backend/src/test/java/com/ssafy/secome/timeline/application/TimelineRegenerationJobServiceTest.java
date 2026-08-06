package com.ssafy.secome.timeline.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.timeline.domain.RegenerationStatus;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import com.ssafy.secome.timeline.domain.TimelineRegenerationJob;
import com.ssafy.secome.timeline.domain.TimelineRegenerationJobRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TimelineRegenerationJobServiceTest {

    private static final Long PROJECT = 1L;
    private static final Long MEMBER = 7L;
    private static final String MONDAY = "2026-08-03";
    private static final TimelinePeriod PERIOD = new TimelinePeriod(LocalDate.of(2026, 8, 3));

    @Mock private ProjectMembershipReader projectMembershipReader;
    @Mock private TimelineRegenerationJobRepository jobRepository;
    @Mock private TimelineRegenerationProcessor processor;

    @InjectMocks private TimelineRegenerationJobService timelineRegenerationJobService;

    @Captor private ArgumentCaptor<TimelineRegenerationJob> jobCaptor;

    @Test
    @DisplayName("요청은 잡을 저장하고 워커에 넘긴 뒤 jobId 를 준다 — 여기서 AI 를 기다리지 않는다")
    void 요청은_큐에_넣고_바로_돌아온다() {
        givenMember();
        when(jobRepository.save(any())).thenAnswer(inv -> withId(inv.getArgument(0), 42L));

        Long jobId = timelineRegenerationJobService.request(PROJECT, MONDAY, MEMBER);

        assertThat(jobId).isEqualTo(42L);
        verify(processor).process(42L);
        verify(jobRepository).save(jobCaptor.capture());
        assertThat(jobCaptor.getValue().getStatus()).isEqualTo(RegenerationStatus.PENDING);
        assertThat(jobCaptor.getValue().getPeriodStart()).isEqualTo(LocalDate.of(2026, 8, 3));
    }

    @Test
    @DisplayName("멤버가 아니면 거절하고 잡을 만들지 않는다")
    void 멤버가_아니면_거절한다() {
        when(projectMembershipReader.isMember(PROJECT, MEMBER)).thenReturn(false);

        assertThatThrownBy(() -> timelineRegenerationJobService.request(PROJECT, MONDAY, MEMBER))
                .isInstanceOf(NotProjectMemberException.class);
        verify(jobRepository, never()).save(any());
        verify(processor, never()).process(anyLong());
    }

    @Test
    @DisplayName("월요일이 아닌 날짜는 400 이다 — IllegalArgumentException 을 그대로 두면 500 이 나간다")
    void 월요일이_아니면_거절한다() {
        givenMember();

        assertThatThrownBy(() -> timelineRegenerationJobService.request(PROJECT, "2026-08-05", MEMBER))
                .isInstanceOf(InvalidTimelinePeriodException.class);
        verify(jobRepository, never()).save(any());
    }

    @Test
    @DisplayName("날짜가 아닌 문자열도 400 이다")
    void 날짜가_아니면_거절한다() {
        givenMember();

        assertThatThrownBy(() -> timelineRegenerationJobService.request(PROJECT, "지난주", MEMBER))
                .isInstanceOf(InvalidTimelinePeriodException.class);
        verify(jobRepository, never()).save(any());
    }

    @Test
    @DisplayName("이미 도는 잡이 있으면 그것을 돌려준다 — 거절하면 부르는 쪽이 그 잡을 따라갈 수 없다")
    void 이미_도는_잡을_돌려준다() {
        givenMember();
        when(jobRepository.findFirstByProjectIdAndPeriodStartAndStatusInOrderByIdDesc(
                eq(PROJECT), eq(LocalDate.of(2026, 8, 3)), any()))
                .thenReturn(Optional.of(withId(
                        TimelineRegenerationJob.queue(PROJECT, PERIOD, MEMBER), 7L)));

        Long jobId = timelineRegenerationJobService.request(PROJECT, MONDAY, MEMBER);

        assertThat(jobId).isEqualTo(7L);
        // 더블클릭이 이 길로 흡수된다 — gpt-5 는 한 번만 나간다
        verify(jobRepository, never()).save(any());
        verify(processor, never()).process(anyLong());
    }

    @Test
    @DisplayName("워커가 안 받으면 잡을 실패로 닫는다 — PENDING 으로 남으면 그 구간이 영원히 막힌다")
    void 큐가_넘치면_잡을_닫는다() {
        givenMember();
        when(jobRepository.save(any())).thenAnswer(inv -> withId(inv.getArgument(0), 42L));
        doThrow(new TaskRejectedException("queue full")).when(processor).process(42L);

        assertThatThrownBy(() -> timelineRegenerationJobService.request(PROJECT, MONDAY, MEMBER))
                .isInstanceOf(TaskRejectedException.class);

        verify(jobRepository, org.mockito.Mockito.times(2)).save(jobCaptor.capture());
        assertThat(jobCaptor.getValue().getStatus()).isEqualTo(RegenerationStatus.FAILED);
        assertThat(jobCaptor.getValue().getFailureReason()).isNotBlank();
    }

    @Test
    @DisplayName("남의 프로젝트 잡은 못 읽는다 — 조회가 projectId 까지 맞아야 한다")
    void 없는_잡은_404() {
        givenMember();
        when(jobRepository.findByIdAndProjectId(99L, PROJECT)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> timelineRegenerationJobService.get(PROJECT, 99L, MEMBER))
                .isInstanceOf(TimelineRegenerationJobNotFoundException.class);
    }

    private void givenMember() {
        when(projectMembershipReader.isMember(PROJECT, MEMBER)).thenReturn(true);
    }

    private static TimelineRegenerationJob withId(TimelineRegenerationJob job, Long id) {
        ReflectionTestUtils.setField(job, "id", id);
        return job;
    }
}
