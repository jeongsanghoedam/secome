package com.ssafy.secome.timeline.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.ai.application.ForecastGroup;
import com.ssafy.secome.ai.application.GeneratedTimelineEntry;
import com.ssafy.secome.ai.application.TimelineEntryAiService;
import com.ssafy.secome.ai.application.TimelinePeriodInput;
import com.ssafy.secome.document.application.DocumentChangeReader;
import com.ssafy.secome.meeting.application.MeetingPeriodReader;
import com.ssafy.secome.meeting.application.PeriodMeeting;
import com.ssafy.secome.minutes.application.MeetingMinutesReader;
import com.ssafy.secome.minutes.application.PeriodMinutes;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.timeline.domain.EntryKind;
import com.ssafy.secome.timeline.domain.TimelineCounts;
import com.ssafy.secome.timeline.domain.TimelineEntry;
import com.ssafy.secome.timeline.domain.TimelineEntryRepository;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TimelineGenerationServiceTest {

    private static final Long PROJECT = 1L;
    private static final Long MEMBER = 7L;
    private static final TimelinePeriod PERIOD = new TimelinePeriod(LocalDate.of(2026, 8, 3));
    // 다음 구간(8/10)이 아직 오지 않은 시각 / 이미 도래한 시각. 경계는 한국 시각 8/10 00:00 이다.
    private static final Instant BEFORE_NEXT_PERIOD = Instant.parse("2026-08-09T14:00:00Z");
    private static final Instant AFTER_NEXT_PERIOD = Instant.parse("2026-08-10T01:00:00Z");

    @Mock private ProjectMembershipReader projectMembershipReader;
    @Mock private MeetingPeriodReader meetingPeriodReader;
    @Mock private MeetingMinutesReader meetingMinutesReader;
    @Mock private DocumentChangeReader documentChangeReader;
    @Mock private TimelineEntryAiService timelineEntryAiService;
    @Mock private TimelineEntryRepository timelineEntryRepository;

    @InjectMocks private TimelineGenerationService timelineGenerationService;

    @Captor private ArgumentCaptor<List<TimelineEntry>> savedCaptor;

    // 기본은 "아무것도 저장돼 있지 않음". 각 테스트가 필요한 구간만 덮어쓴다.
    // lenient 인 이유: 권한이나 회의록에서 먼저 끝나는 테스트는 저장소를 아예 보지 않는다.
    @BeforeEach
    void 저장된_항목이_없는_상태로_시작한다() {
        lenient().when(timelineEntryRepository.findByProjectIdAndPeriodStartAndKind(anyLong(), any(), any()))
                .thenReturn(Optional.empty());
    }

    // --- 배치가 건너뛰는 경우 -------------------------------------------------

    @Test
    @DisplayName("이미 만든 요약은 배치가 다시 만들지 않는다 — 결과가 같은데 AI 호출만 나간다")
    void 요약이_있으면_배치는_건너뛴다() {
        when(timelineEntryRepository.findByProjectIdAndPeriodStartAndKind(
                PROJECT, PERIOD.start(), EntryKind.ACTUAL))
                .thenReturn(Optional.of(actualEntry()));

        boolean generated = timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        assertThat(generated).isFalse();
        verify(timelineEntryAiService, never()).compose(any());
        verify(timelineEntryRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("회의록이 없는 주는 배치가 건너뛴다 — 회의 없는 주는 흔하고 오류가 아니다")
    void 회의록이_없으면_배치는_건너뛴다() {
        givenMeetingsWithoutMinutes();

        boolean generated = timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        assertThat(generated).isFalse();
        verify(timelineEntryAiService, never()).compose(any());
        verify(timelineEntryRepository, never()).saveAll(any());
    }

    // --- 재생성 요청 -----------------------------------------------------------

    @Test
    @DisplayName("회의록이 없는 주를 다시 만들라고 하면 알린다 — 조용히 성공하면 화면이 왜 그대로인지 모른다")
    void 회의록이_없으면_재생성은_예외다() {
        when(projectMembershipReader.isMember(PROJECT, MEMBER)).thenReturn(true);
        givenMeetingsWithoutMinutes();

        assertThatThrownBy(() ->
                timelineGenerationService.regenerate(PROJECT, PERIOD, MEMBER, BEFORE_NEXT_PERIOD))
                .isInstanceOf(MinutesNotFoundInPeriodException.class);
    }

    @Test
    @DisplayName("멤버가 아니면 재생성을 거절하고 AI 를 부르지 않는다")
    void 멤버가_아니면_거절한다() {
        when(projectMembershipReader.isMember(PROJECT, MEMBER)).thenReturn(false);

        assertThatThrownBy(() ->
                timelineGenerationService.regenerate(PROJECT, PERIOD, MEMBER, BEFORE_NEXT_PERIOD))
                .isInstanceOf(NotProjectMemberException.class);
        verify(timelineEntryAiService, never()).composeRequestedBy(any(), anyLong());
    }

    @Test
    @DisplayName("재생성은 이미 있는 요약을 덮어쓴다")
    void 재생성은_요약을_덮어쓴다() {
        TimelineEntry existing = actualEntry();
        when(projectMembershipReader.isMember(PROJECT, MEMBER)).thenReturn(true);
        when(timelineEntryRepository.findByProjectIdAndPeriodStartAndKind(
                PROJECT, PERIOD.start(), EntryKind.ACTUAL))
                .thenReturn(Optional.of(existing));
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.composeRequestedBy(any(), eq(MEMBER))).thenReturn(generated());

        timelineGenerationService.regenerate(PROJECT, PERIOD, MEMBER, BEFORE_NEXT_PERIOD);

        verify(timelineEntryRepository).saveAll(savedCaptor.capture());
        assertThat(existing.getHeadline()).isEqualTo("이번 주 머리말");
        assertThat(savedCaptor.getValue()).contains(existing);
    }

    // --- 제안 동결 — 이 기능의 핵심 규칙 ---------------------------------------

    @Test
    @DisplayName("도래한 구간의 제안은 손대지 않는다 — 그게 채점의 기준선이다")
    void 도래한_구간의_제안은_얼어붙는다() {
        TimelineEntry frozen = forecastEntry(PERIOD.next(), "지난주에 한 제안");
        when(timelineEntryRepository.findByProjectIdAndPeriodStartAndKind(
                PROJECT, PERIOD.next().start(), EntryKind.FORECAST))
                .thenReturn(Optional.of(frozen));
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, AFTER_NEXT_PERIOD);

        verify(timelineEntryRepository).saveAll(savedCaptor.capture());
        assertThat(frozen.getHeadline()).isEqualTo("지난주에 한 제안");
        assertThat(savedCaptor.getValue()).doesNotContain(frozen);
    }

    @Test
    @DisplayName("아직 오지 않은 구간의 제안은 최신으로 갈아끼운다")
    void 안_온_구간의_제안은_덮어쓴다() {
        TimelineEntry stale = forecastEntry(PERIOD.next(), "지난주에 한 제안");
        when(timelineEntryRepository.findByProjectIdAndPeriodStartAndKind(
                PROJECT, PERIOD.next().start(), EntryKind.FORECAST))
                .thenReturn(Optional.of(stale));
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        verify(timelineEntryRepository).saveAll(savedCaptor.capture());
        assertThat(stale.getHeadline()).isEqualTo("차주 제안");
        assertThat(savedCaptor.getValue()).contains(stale);
    }

    @Test
    @DisplayName("제안이 없는 시야는 칸을 만들지 않는다 — 근거가 없어 못 한 것이라 빈 칸이 맞다")
    void 제안이_없으면_칸을_만들지_않는다() {
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.compose(any())).thenReturn(new GeneratedTimelineEntry(
                "{\"headline\":\"이번 주 머리말\"}", "이번 주 머리말", 3, 2, 1, null, null));

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        verify(timelineEntryRepository).saveAll(savedCaptor.capture());
        assertThat(savedCaptor.getValue()).hasSize(1);
        assertThat(savedCaptor.getValue().getFirst().getKind()).isEqualTo(EntryKind.ACTUAL);
    }

    @Test
    @DisplayName("요약과 두 제안이 한 번에 저장된다 — 반쯤 만들어진 구간을 남기지 않는다")
    void 요약과_제안이_함께_저장된다() {
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        verify(timelineEntryRepository).saveAll(savedCaptor.capture());
        assertThat(savedCaptor.getValue()).hasSize(3);
        assertThat(savedCaptor.getValue()).extracting(TimelineEntry::getPeriodStart)
                .containsExactly(PERIOD.start(), PERIOD.next().start(), PERIOD.next().next().start());
    }

    // --- 재료 -----------------------------------------------------------------

    @Test
    @DisplayName("회의록을 회의가 열린 순서로 세우고, 회의록 없는 회의는 뺀다")
    void 회의록을_회의_순서로_세운다() {
        when(meetingPeriodReader.startedIn(eq(PROJECT), any(), any())).thenReturn(List.of(
                new PeriodMeeting(10L, "1차", Instant.parse("2026-08-04T01:00:00Z")),
                new PeriodMeeting(11L, "회의록 없는 회의", Instant.parse("2026-08-05T01:00:00Z")),
                new PeriodMeeting(12L, "2차", Instant.parse("2026-08-06T01:00:00Z"))));
        // 조회 순서를 일부러 뒤집어 둔다 — 세우는 책임이 서비스에 있는지 보려는 것이다
        when(meetingMinutesReader.ofMeetings(any())).thenReturn(List.of(
                new PeriodMinutes(12L, "2차 회의록", "나중 본문"),
                new PeriodMinutes(10L, "1차 회의록", "먼저 본문")));
        when(documentChangeReader.appliedTitles(eq(PROJECT), any(), any())).thenReturn(List.of("문서"));
        when(documentChangeReader.createdTitles(eq(PROJECT), any(), any())).thenReturn(List.of());
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        ArgumentCaptor<TimelinePeriodInput> input = ArgumentCaptor.forClass(TimelinePeriodInput.class);
        verify(timelineEntryAiService).compose(input.capture());
        assertThat(input.getValue().meetingNotes()).extracting("title")
                .containsExactly("1차 회의록", "2차 회의록");
    }

    @Test
    @DisplayName("회의 수는 회의록 있는 회의만 센다")
    void 회의록_있는_회의만_센다() {
        when(meetingPeriodReader.startedIn(eq(PROJECT), any(), any())).thenReturn(List.of(
                new PeriodMeeting(10L, "1차", Instant.parse("2026-08-04T01:00:00Z")),
                new PeriodMeeting(11L, "회의록 없는 회의", Instant.parse("2026-08-05T01:00:00Z"))));
        when(meetingMinutesReader.ofMeetings(any()))
                .thenReturn(List.of(new PeriodMinutes(10L, "1차 회의록", "본문")));
        when(documentChangeReader.appliedTitles(eq(PROJECT), any(), any()))
                .thenReturn(List.of("문서 하나", "문서 둘"));
        when(documentChangeReader.createdTitles(eq(PROJECT), any(), any())).thenReturn(List.of());
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        verify(timelineEntryRepository).saveAll(savedCaptor.capture());
        TimelineEntry actual = savedCaptor.getValue().getFirst();
        assertThat(actual.getMeetingCount()).isEqualTo(1);
        assertThat(actual.getAppliedRevisionCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("직전 구간 요약의 본문을 손대지 않고 그대로 넘긴다 — 미결 전환과 채점이 여기서 나온다")
    void 직전_구간_본문을_그대로_넘긴다() {
        String previousBody = "{\"headline\":\"지난주\",\"forecasts\":[{\"horizon\":\"NEXT\"}]}";
        when(timelineEntryRepository.findByProjectIdAndPeriodStartAndKind(
                PROJECT, PERIOD.previous().start(), EntryKind.ACTUAL))
                .thenReturn(Optional.of(entryWithBody(PERIOD.previous(), previousBody)));
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        ArgumentCaptor<TimelinePeriodInput> input = ArgumentCaptor.forClass(TimelinePeriodInput.class);
        verify(timelineEntryAiService).compose(input.capture());
        assertThat(input.getValue().previousEntryBody()).isEqualTo(previousBody);
    }

    @Test
    @DisplayName("첫 구간은 직전 본문이 없다")
    void 첫_구간은_직전_본문이_없다() {
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        ArgumentCaptor<TimelinePeriodInput> input = ArgumentCaptor.forClass(TimelinePeriodInput.class);
        verify(timelineEntryAiService).compose(input.capture());
        assertThat(input.getValue().previousEntryBody()).isNull();
    }

    // --- 만들기 ----------------------------------------------------------------

    private void givenMeetingsWithMinutes() {
        when(meetingPeriodReader.startedIn(eq(PROJECT), any(), any()))
                .thenReturn(List.of(new PeriodMeeting(10L, "회의", Instant.parse("2026-08-04T01:00:00Z"))));
        when(meetingMinutesReader.ofMeetings(any()))
                .thenReturn(List.of(new PeriodMinutes(10L, "회의록", "본문")));
        when(documentChangeReader.appliedTitles(eq(PROJECT), any(), any())).thenReturn(List.of("문서"));
        when(documentChangeReader.createdTitles(eq(PROJECT), any(), any())).thenReturn(List.of());
    }

    private void givenMeetingsWithoutMinutes() {
        when(meetingPeriodReader.startedIn(eq(PROJECT), any(), any()))
                .thenReturn(List.of(new PeriodMeeting(10L, "회의록 없는 회의", Instant.parse("2026-08-04T01:00:00Z"))));
        when(meetingMinutesReader.ofMeetings(any())).thenReturn(List.of());
    }

    private static GeneratedTimelineEntry generated() {
        return new GeneratedTimelineEntry(
                "{\"headline\":\"이번 주 머리말\"}", "이번 주 머리말", 3, 2, 1,
                new ForecastGroup("차주 제안", "{\"forecasts\":[]}", 2),
                new ForecastGroup("2주 후 제안", "{\"forecasts\":[]}", 1));
    }

    private static TimelineEntry actualEntry() {
        return entryWithBody(PERIOD, "{\"headline\":\"옛 머리말\"}");
    }

    private static TimelineEntry entryWithBody(TimelinePeriod period, String body) {
        return TimelineEntry.create(PROJECT, period, EntryKind.ACTUAL, "옛 머리말", body,
                TimelineCounts.none(), BEFORE_NEXT_PERIOD);
    }

    private static TimelineEntry forecastEntry(TimelinePeriod period, String headline) {
        return TimelineEntry.create(PROJECT, period, EntryKind.FORECAST, headline,
                "{\"forecasts\":[]}", TimelineCounts.none(), BEFORE_NEXT_PERIOD);
    }
}
