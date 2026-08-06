package com.ssafy.secome.timeline.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.application.ProjectReader;
import com.ssafy.secome.timeline.domain.EntryKind;
import com.ssafy.secome.timeline.domain.TimelineContent;
import com.ssafy.secome.timeline.domain.TimelineCounts;
import com.ssafy.secome.timeline.domain.TimelineEntry;
import com.ssafy.secome.timeline.domain.TimelineEntryRepository;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TimelineServiceTest {

    private static final Long PROJECT = 1L;
    private static final Long MEMBER = 7L;
    private static final TimelinePeriod THIS_WEEK = new TimelinePeriod(LocalDate.of(2026, 8, 3));
    private static final TimelinePeriod NEXT_WEEK = THIS_WEEK.next();
    private static final Instant GENERATED_AT = Instant.parse("2026-08-10T00:05:00Z");
    private static final String LINKS = "{\"meetings\":[{\"id\":15,\"title\":\"3차 회의\"}],"
            + "\"documents\":[{\"id\":\"3f2a1c9e-0000-0000-0000-000000000000\","
            + "\"title\":\"쇼핑몰 요구사항 명세서\"}]}";

    @Mock private ProjectReader projectReader;
    @Mock private ProjectMembershipReader projectMembershipReader;
    @Mock private TimelineEntryRepository timelineEntryRepository;

    @InjectMocks private TimelineService timelineService;

    // --- 권한 ------------------------------------------------------------------

    @Test
    @DisplayName("멤버가 아니면 항목이 있는지조차 알려주지 않는다")
    void 멤버가_아니면_거절한다() {
        when(projectReader.exists(PROJECT)).thenReturn(true);
        when(projectMembershipReader.isMember(PROJECT, MEMBER)).thenReturn(false);

        assertThatThrownBy(() -> timelineService.getTimeline(PROJECT, MEMBER))
                .isInstanceOf(NotProjectMemberException.class);
        verify(timelineEntryRepository, never()).findByProjectIdOrderByPeriodStartDesc(anyLong());
    }

    @Test
    @DisplayName("없는 프로젝트는 멤버십을 따지기 전에 404 다")
    void 없는_프로젝트는_404_다() {
        when(projectReader.exists(PROJECT)).thenReturn(false);

        assertThatThrownBy(() -> timelineService.getTimeline(PROJECT, MEMBER))
                .isInstanceOf(ProjectNotFoundException.class);
        verify(projectMembershipReader, never()).isMember(anyLong(), anyLong());
        verify(timelineEntryRepository, never()).findByProjectIdOrderByPeriodStartDesc(anyLong());
    }

    // --- 조회 ------------------------------------------------------------------

    @Test
    @DisplayName("최신 구간부터 돌려준다 — 연혁은 위에서 아래로 훑는 화면이다")
    void 최신_구간부터_돌려준다() {
        givenMember();
        when(timelineEntryRepository.findByProjectIdOrderByPeriodStartDesc(PROJECT)).thenReturn(List.of(
                forecast(NEXT_WEEK),
                actual(THIS_WEEK)));

        List<TimelineEntryResult> results = timelineService.getTimeline(PROJECT, MEMBER);

        assertThat(results).extracting(TimelineEntryResult::periodStart)
                .containsExactly(NEXT_WEEK.start(), THIS_WEEK.start());
        assertThat(results).extracting(TimelineEntryResult::kind)
                .containsExactly(EntryKind.FORECAST, EntryKind.ACTUAL);
    }

    @Test
    @DisplayName("본문은 저장된 JSON 원본 그대로 넘긴다 — 뜯었다 조립하면 필드가 조용히 빠진다")
    void 본문을_그대로_넘긴다() {
        String body = "{\"headline\":\"반품 30일\",\"decisions\":[{\"text\":\"반품 기한 30일\"}]}";
        givenMember();
        when(timelineEntryRepository.findByProjectIdOrderByPeriodStartDesc(PROJECT))
                .thenReturn(List.of(TimelineEntry.create(PROJECT, THIS_WEEK, EntryKind.ACTUAL,
                        new TimelineContent("반품 30일", body, null),
                        new TimelineCounts(1, 8, 4, 4, 0), GENERATED_AT)));

        List<TimelineEntryResult> results = timelineService.getTimeline(PROJECT, MEMBER);

        assertThat(results).singleElement()
                .extracting(TimelineEntryResult::body)
                .isEqualTo(body);
    }

    @Test
    @DisplayName("근거 링크도 저장된 JSON 그대로 넘기고, 제안 칸은 null 이다")
    void 근거_링크를_그대로_넘긴다() {
        givenMember();
        when(timelineEntryRepository.findByProjectIdOrderByPeriodStartDesc(PROJECT))
                .thenReturn(List.of(forecast(NEXT_WEEK), actual(THIS_WEEK)));

        List<TimelineEntryResult> results = timelineService.getTimeline(PROJECT, MEMBER);

        assertThat(results).extracting(TimelineEntryResult::links)
                .containsExactly(null, LINKS);
    }

    @Test
    @DisplayName("접힌 카드가 읽는 숫자를 항목에서 그대로 옮긴다")
    void 집계_수를_그대로_옮긴다() {
        givenMember();
        when(timelineEntryRepository.findByProjectIdOrderByPeriodStartDesc(PROJECT))
                .thenReturn(List.of(actual(THIS_WEEK)));

        TimelineEntryResult result = timelineService.getTimeline(PROJECT, MEMBER).getFirst();

        assertThat(result.headline()).isEqualTo("반품 30일·검수 후 환불 확정");
        assertThat(result.meetingCount()).isEqualTo(1);
        assertThat(result.decisionCount()).isEqualTo(8);
        assertThat(result.appliedRevisionCount()).isEqualTo(4);
        assertThat(result.openIssueCount()).isEqualTo(4);
        assertThat(result.resolvedCount()).isZero();
        assertThat(result.generatedAt()).isEqualTo(GENERATED_AT);
    }

    @Test
    @DisplayName("항목이 하나도 없는 프로젝트는 빈 목록이다 — 오류가 아니다")
    void 항목이_없으면_빈_목록이다() {
        givenMember();
        when(timelineEntryRepository.findByProjectIdOrderByPeriodStartDesc(PROJECT))
                .thenReturn(List.of());

        assertThat(timelineService.getTimeline(PROJECT, MEMBER)).isEmpty();
    }

    // --- 만들기 ----------------------------------------------------------------

    private void givenMember() {
        when(projectReader.exists(PROJECT)).thenReturn(true);
        when(projectMembershipReader.isMember(PROJECT, MEMBER)).thenReturn(true);
    }

    private static TimelineEntry actual(TimelinePeriod period) {
        return TimelineEntry.create(PROJECT, period, EntryKind.ACTUAL,
                new TimelineContent("반품 30일·검수 후 환불 확정",
                        "{\"headline\":\"반품 30일·검수 후 환불 확정\"}", LINKS),
                new TimelineCounts(1, 8, 4, 4, 0), GENERATED_AT);
    }

    private static TimelineEntry forecast(TimelinePeriod period) {
        return TimelineEntry.create(PROJECT, period, EntryKind.FORECAST,
                TimelineContent.forecast("결제 연동 마무리 제안", "{\"forecasts\":[{\"horizon\":\"NEXT\"}]}"),
                TimelineCounts.none(), GENERATED_AT);
    }
}
