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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.secome.ai.application.ForecastGroup;
import com.ssafy.secome.ai.application.GeneratedTimelineEntry;
import com.ssafy.secome.ai.application.TimelineEntryAiService;
import com.ssafy.secome.ai.application.TimelinePeriodInput;
import com.ssafy.secome.document.application.AppliedDocument;
import com.ssafy.secome.document.application.DocumentChangeReader;
import com.ssafy.secome.meeting.application.MeetingPeriodReader;
import com.ssafy.secome.meeting.application.PeriodMeeting;
import com.ssafy.secome.minutes.application.MeetingMinutesReader;
import com.ssafy.secome.minutes.application.PeriodMinutes;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.timeline.domain.EntryKind;
import com.ssafy.secome.timeline.domain.TimelineContent;
import com.ssafy.secome.timeline.domain.TimelineCounts;
import com.ssafy.secome.timeline.domain.TimelineEntry;
import com.ssafy.secome.timeline.domain.TimelineEntryRepository;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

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
    // 링크 JSON 을 실제로 쓰는지 보려는 것이라 흉내내지 않고 진짜를 넣는다.
    @Spy private ObjectMapper objectMapper = new ObjectMapper();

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

        var generated = timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        assertThat(generated).isEmpty();
        verify(timelineEntryAiService, never()).compose(any());
        verify(timelineEntryRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("회의록이 없는 주는 배치가 건너뛴다 — 회의 없는 주는 흔하고 오류가 아니다")
    void 회의록이_없으면_배치는_건너뛴다() {
        givenMeetingsWithoutMinutes();

        var generated = timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        assertThat(generated).isEmpty();
        verify(timelineEntryAiService, never()).compose(any());
        verify(timelineEntryRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("본문이 빈 회의록은 없는 것으로 본다 — AI 서버가 422 로 거절해 구간 전체가 죽는다")
    void 본문이_빈_회의록은_세지_않는다() {
        when(meetingPeriodReader.startedIn(eq(PROJECT), any(), any()))
                .thenReturn(List.of(new PeriodMeeting(1L, "빈 회의록", Instant.parse("2026-08-04T01:00:00Z"))));
        when(meetingMinutesReader.ofMeetings(List.of(1L)))
                .thenReturn(List.of(new PeriodMinutes(1L, "제목", "   ")));

        var generated = timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        assertThat(generated).isEmpty();
        verify(timelineEntryAiService, never()).compose(any());
    }

    // --- 저장이 겹쳤을 때 -------------------------------------------------------
    //
    // 존재 확인과 저장 사이에 AI 호출(20초~2분)이 통째로 들어가고 그 구간은 트랜잭션 밖이다.
    // 그 창에서 다른 요청이 같은 구간을 만들면 저장이 유니크 제약에 걸린다.

    @Test
    @DisplayName("배치는 저장이 겹쳐도 예외를 올리지 않는다 — 결과적으로 항목은 있으니 건너뛴 것과 같다")
    void 배치는_저장_충돌을_건너뛴_것으로_본다() {
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.compose(any())).thenReturn(generated());
        when(timelineEntryRepository.saveAll(any()))
                .thenThrow(new DataIntegrityViolationException("uk_project_timeline_entry"));

        var generated = timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        assertThat(generated).isEmpty();
    }

    @Test
    @DisplayName("재생성은 저장이 겹치면 알린다 — 사람이 누른 요청이라 무엇이 일어났는지 답해야 한다")
    void 재생성은_저장_충돌을_알린다() {
        when(projectMembershipReader.isMember(PROJECT, MEMBER)).thenReturn(true);
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.composeRequestedBy(any(), eq(MEMBER))).thenReturn(generated());
        when(timelineEntryRepository.saveAll(any()))
                .thenThrow(new DataIntegrityViolationException("uk_project_timeline_entry"));

        assertThatThrownBy(() ->
                timelineGenerationService.regenerate(PROJECT, PERIOD, MEMBER, BEFORE_NEXT_PERIOD))
                .isInstanceOf(TimelineEntryAlreadyExistsException.class);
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
        when(documentChangeReader.appliedDocuments(eq(PROJECT), any(), any()))
                .thenReturn(List.of(appliedDocument("문서")));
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
        when(documentChangeReader.appliedDocuments(eq(PROJECT), any(), any()))
                .thenReturn(List.of(appliedDocument("문서 하나"), appliedDocument("문서 둘")));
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

    // --- 근거 링크 --------------------------------------------------------------

    @Test
    @DisplayName("요약에 그 구간의 회의와 바뀐 문서를 링크로 붙인다 — 회의록 없는 회의는 빠진다")
    void 요약에_근거_링크를_붙인다() throws Exception {
        AppliedDocument document = appliedDocument("쇼핑몰 요구사항 명세서");
        givenMeetingsWithLinkableMaterials(document);
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        JsonNode links = savedLinks();
        assertThat(links.path("meetings")).hasSize(1);
        assertThat(links.path("meetings").get(0).path("id").asLong()).isEqualTo(15L);
        assertThat(links.path("meetings").get(0).path("title").asText())
                .isEqualTo("3차 회의 (운영 정책 변경 및 관련 문서 갱신)");
        assertThat(links.path("documents")).hasSize(1);
        assertThat(links.path("documents").get(0).path("id").asText())
                .isEqualTo(document.id().toString());
        assertThat(links.path("documents").get(0).path("title").asText())
                .isEqualTo("쇼핑몰 요구사항 명세서");
    }

    @Test
    @DisplayName("문서 링크의 제목은 AI 에 보낸 제목 그대로다 — 그래야 body.changedDocs[].title 과 글자까지 맞는다")
    void 문서_링크의_제목은_AI_에_보낸_제목과_같다() throws Exception {
        givenMeetingsWithLinkableMaterials(
                appliedDocument("쇼핑몰 요구사항 명세서"), appliedDocument("ShopEasy 프론트엔드 기술 검토서"));
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        // AI 는 changedDocs 를 appliedDocuments 의 부분집합으로, 준 표기 그대로 되돌려 준다
        // (ai/docs/API.md 4.8). 출처가 하나이므로 화면이 제목으로 맞추는 것이 항상 성립한다.
        ArgumentCaptor<TimelinePeriodInput> input = ArgumentCaptor.forClass(TimelinePeriodInput.class);
        verify(timelineEntryAiService).compose(input.capture());
        assertThat(savedLinks().path("documents")).extracting(node -> node.path("title").asText())
                .containsExactlyElementsOf(input.getValue().appliedDocuments());
    }

    @Test
    @DisplayName("제안 칸에는 링크가 없다 — 아직 일어나지 않은 일이라 댈 근거가 없다")
    void 제안_칸에는_링크가_없다() {
        givenMeetingsWithMinutes();
        when(timelineEntryAiService.compose(any())).thenReturn(generated());

        timelineGenerationService.generate(PROJECT, PERIOD, BEFORE_NEXT_PERIOD);

        verify(timelineEntryRepository).saveAll(savedCaptor.capture());
        assertThat(savedCaptor.getValue())
                .filteredOn(entry -> entry.getKind() == EntryKind.FORECAST)
                .hasSize(2)
                .allSatisfy(entry -> assertThat(entry.getLinks()).isNull());
    }

    // --- 만들기 ----------------------------------------------------------------

    /** 저장된 요약(ACTUAL)의 links 를 JSON 으로 읽는다. */
    private JsonNode savedLinks() throws Exception {
        verify(timelineEntryRepository).saveAll(savedCaptor.capture());
        return objectMapper.readTree(savedCaptor.getValue().getFirst().getLinks());
    }

    private void givenMeetingsWithLinkableMaterials(AppliedDocument... applied) {
        when(meetingPeriodReader.startedIn(eq(PROJECT), any(), any())).thenReturn(List.of(
                new PeriodMeeting(15L, "3차 회의 (운영 정책 변경 및 관련 문서 갱신)",
                        Instant.parse("2026-08-04T01:00:00Z")),
                new PeriodMeeting(16L, "회의록 없는 회의", Instant.parse("2026-08-05T01:00:00Z"))));
        when(meetingMinutesReader.ofMeetings(any()))
                .thenReturn(List.of(new PeriodMinutes(15L, "3차 회의록", "본문")));
        when(documentChangeReader.appliedDocuments(eq(PROJECT), any(), any()))
                .thenReturn(List.of(applied));
        when(documentChangeReader.createdTitles(eq(PROJECT), any(), any())).thenReturn(List.of());
    }

    private void givenMeetingsWithMinutes() {
        when(meetingPeriodReader.startedIn(eq(PROJECT), any(), any()))
                .thenReturn(List.of(new PeriodMeeting(10L, "회의", Instant.parse("2026-08-04T01:00:00Z"))));
        when(meetingMinutesReader.ofMeetings(any()))
                .thenReturn(List.of(new PeriodMinutes(10L, "회의록", "본문")));
        when(documentChangeReader.appliedDocuments(eq(PROJECT), any(), any()))
                .thenReturn(List.of(appliedDocument("문서")));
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
        return TimelineEntry.create(PROJECT, period, EntryKind.ACTUAL,
                new TimelineContent("옛 머리말", body, "{\"meetings\":[],\"documents\":[]}"),
                TimelineCounts.none(), BEFORE_NEXT_PERIOD);
    }

    private static TimelineEntry forecastEntry(TimelinePeriod period, String headline) {
        return TimelineEntry.create(PROJECT, period, EntryKind.FORECAST,
                TimelineContent.forecast(headline, "{\"forecasts\":[]}"),
                TimelineCounts.none(), BEFORE_NEXT_PERIOD);
    }

    private static AppliedDocument appliedDocument(String title) {
        return new AppliedDocument(UUID.randomUUID(), title);
    }
}
