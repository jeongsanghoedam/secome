package com.ssafy.secome.timeline.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.secome.ai.application.ForecastGroup;
import com.ssafy.secome.ai.application.GeneratedTimelineEntry;
import com.ssafy.secome.ai.application.TimelineEntryAiService;
import com.ssafy.secome.ai.application.TimelineMeetingNote;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * 한 구간의 연혁 항목을 만든다. 재료를 모으고, AI 에 맡기고, 저장한다.
 *
 * <p><b>클래스에 {@code @Transactional} 을 붙이지 않았다.</b> 가운데 AI 호출이 20초~2분 걸리는데,
 * 그걸 트랜잭션 안에 두면 커넥션 하나가 그 시간 내내 묶인다. 대신 저장을 {@code saveAll} 한 번으로
 * 모아 요약과 두 제안이 함께 들어가거나 함께 안 들어가게 한다 — 트랜잭션이 필요한 곳은 거기뿐이다.
 *
 * <p>다른 도메인의 재료는 각 도메인의 Reader 로만 읽는다 (ADR 0019).
 */
@Service
@RequiredArgsConstructor
public class TimelineGenerationService {

    private final ProjectMembershipReader projectMembershipReader;
    private final MeetingPeriodReader meetingPeriodReader;
    private final MeetingMinutesReader meetingMinutesReader;
    private final DocumentChangeReader documentChangeReader;
    private final TimelineEntryAiService timelineEntryAiService;
    private final TimelineEntryRepository timelineEntryRepository;
    private final ObjectMapper objectMapper;

    /**
     * 주간 배치가 부른다.
     *
     * <p>이미 만들어 둔 요약은 <b>다시 만들지 않는다.</b> 지난 구간을 또 요약해 봐야 결과가 거의
     * 같은데 AI 호출만 나간다. 회의록이 없는 주도 그냥 건너뛴다 — 회의 없는 주는 흔하고 오류가 아니다.
     *
     * <p>맨 위 존재 확인과 저장 사이에 AI 호출이 통째로 들어가서, 그 사이에 사람이 재생성을 눌렀으면
     * 저장이 유니크 제약에 걸린다. 그때도 <b>결과적으로 항목은 있다</b> — 배치에는 건너뛴 것과 같은
     * 일이라 예외로 올리지 않고 빈 값으로 돌린다.
     *
     * @return 만든 요약. 건너뛰었으면 빈 값이다. 부르는 쪽이 이 값으로 알림 본문을 짓는다 —
     *         숫자를 다시 조회하지 않게 만든 것을 그대로 돌려준다.
     */
    public Optional<TimelineEntryResult> generate(Long projectId, TimelinePeriod period, Instant now) {
        if (findEntry(projectId, period, EntryKind.ACTUAL).isPresent()) {
            return Optional.empty();
        }
        PeriodMaterials materials = collect(projectId, period).orElse(null);
        if (materials == null) {
            return Optional.empty();
        }
        try {
            TimelineEntry saved =
                    save(projectId, period, timelineEntryAiService.compose(materials.input()), materials, now);
            return Optional.of(TimelineEntryResult.from(saved));
        } catch (TimelineEntryAlreadyExistsException e) {
            return Optional.empty();
        }
    }

    /**
     * 사람이 "이 주를 다시 만들라" 고 눌렀을 때. 요약을 덮어쓴다.
     *
     * <p>배치와 달리 회의록이 없으면 예외로 알린다 — 아무 일도 안 일어났는데 성공했다고 답하면
     * 사용자가 화면이 왜 그대로인지 알 수 없다.
     *
     * <p>배치와 동시에 눌러 저장이 겹치면 {@link TimelineEntryAlreadyExistsException} 이 그대로
     * 올라간다(409). 배치와 달리 조용히 넘기지 않는 것도 같은 이유다 — 사람이 누른 요청이라
     * 무엇이 일어났는지 답해야 한다.
     */
    public void regenerate(Long projectId, TimelinePeriod period, Long requesterId, Instant now) {
        requireMember(projectId, requesterId);
        PeriodMaterials materials = collect(projectId, period)
                .orElseThrow(() -> new MinutesNotFoundInPeriodException(projectId, period.start()));
        GeneratedTimelineEntry generated =
                timelineEntryAiService.composeRequestedBy(materials.input(), requesterId);
        save(projectId, period, generated, materials, now);
    }

    // --- 재료 모으기 -----------------------------------------------------------

    /** 회의록이 하나도 없으면 빈 값이다 — 요약할 근거가 회의록이라 그 구간은 항목을 만들지 않는다. */
    private Optional<PeriodMaterials> collect(Long projectId, TimelinePeriod period) {
        List<PeriodMeeting> meetings =
                meetingPeriodReader.startedIn(projectId, period.startsAt(), period.endsAt());
        List<RecordedMeeting> recorded = notesInMeetingOrder(meetings);
        if (recorded.isEmpty()) {
            return Optional.empty();
        }

        List<AppliedDocument> applied =
                documentChangeReader.appliedDocuments(projectId, period.startsAt(), period.endsAt());

        // AI 에 보낼 제목과 링크에 담을 (id, 제목) 이 applied 하나에서 함께 나온다. 그래서
        // links.documents[].title 과 body.changedDocs[].title 이 글자까지 같다 — AI 는 우리가 준
        // 표기를 그대로 되돌려 주고, 화면은 그 제목으로 둘을 맞춰 링크를 건다.
        return Optional.of(new PeriodMaterials(
                aiInput(projectId, period, recorded, applied),
                links(recorded, applied)));
    }

    private TimelinePeriodInput aiInput(Long projectId, TimelinePeriod period,
            List<RecordedMeeting> recorded, List<AppliedDocument> applied) {
        return new TimelinePeriodInput(
                period.label(),
                recorded.stream().map(RecordedMeeting::note).toList(),
                applied.stream().map(AppliedDocument::title).toList(),
                documentChangeReader.createdTitles(projectId, period.startsAt(), period.endsAt()),
                previousBody(projectId, period));
    }

    /**
     * 회의록을 회의가 열린 순서로 세운다. 회의록이 없는 회의는 여기서 빠지므로,
     * <b>남은 개수가 곧 "회의록 있는 회의" 수</b>다 — 연혁이 세는 회의는 그것뿐이다.
     *
     * <p>회의록만이 아니라 회의까지 들고 나온다. 근거 링크가 걸리는 대상이 회의이고,
     * 무엇에 링크를 걸 수 있는지를 아는 곳이 여기 하나이기 때문이다.
     *
     * <p><b>본문이 빈 회의록은 없는 것으로 본다.</b> AI 서버가 빈 본문을 422 로 거절해서
     * (ai/projects/schemas.py 의 {@code min_length=1}) 그런 회의록 하나가 그 구간 전체를 죽인다.
     * 어차피 요약할 글자가 없으니 여기서 빼는 편이 맞다 — 회의 수에서도 함께 빠진다.
     */
    private List<RecordedMeeting> notesInMeetingOrder(List<PeriodMeeting> meetings) {
        Map<Long, PeriodMinutes> byMeeting = meetingMinutesReader
                .ofMeetings(meetings.stream().map(PeriodMeeting::id).toList()).stream()
                .filter(minutes -> minutes.content() != null && !minutes.content().isBlank())
                .collect(Collectors.toMap(PeriodMinutes::meetingId, Function.identity()));

        return meetings.stream()
                .filter(meeting -> byMeeting.containsKey(meeting.id()))
                .map(meeting -> new RecordedMeeting(meeting, byMeeting.get(meeting.id())))
                .toList();
    }

    /** 요약의 근거 목록. 여기 담기는 ID 는 전부 우리가 아는 값이라 AI 에 물어보지 않는다. */
    private static TimelineLinks links(List<RecordedMeeting> recorded, List<AppliedDocument> applied) {
        return new TimelineLinks(
                recorded.stream()
                        .map(meeting -> new TimelineLinks.MeetingLink(meeting.id(), meeting.title()))
                        .toList(),
                applied.stream()
                        .map(document -> new TimelineLinks.DocumentLink(document.id(), document.title()))
                        .toList());
    }

    /** 우리가 방금 만든 record 라 직렬화가 실패할 수 없다. 실패했다면 조용히 넘길 일이 아니다. */
    private String toJson(TimelineLinks links) {
        try {
            return objectMapper.writeValueAsString(links);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("연혁 근거 링크를 JSON 으로 쓰지 못했다", e);
        }
    }

    /**
     * 직전 구간 요약의 본문. 미결이 풀렸는지와 지난 제안이 처리됐는지가 전부 여기서 나온다.
     * 저장된 것을 손대지 않고 그대로 넘긴다 (ADR 0020).
     */
    private String previousBody(Long projectId, TimelinePeriod period) {
        return findEntry(projectId, period.previous(), EntryKind.ACTUAL)
                .map(TimelineEntry::getBody)
                .orElse(null);
    }

    // --- 저장 -----------------------------------------------------------------

    /**
     * 요약과 두 제안을 한 번에 넣는다. 반쯤 만들어진 구간을 남기지 않으려는 것이다.
     *
     * <p>이 위의 존재 확인은 AI 호출 전에 했고 그 사이는 트랜잭션 밖이라, 같은 구간을 동시에 만든
     * 요청이 있으면 여기서 {@code uk_project_timeline_entry} 에 걸린다. 그대로 흘리면 500 이
     * 나가므로 의도한 예외로 바꾼다 — 무엇을 할지는 부르는 쪽이 정한다.
     */
    private TimelineEntry save(Long projectId, TimelinePeriod period, GeneratedTimelineEntry generated,
            PeriodMaterials materials, Instant now) {
        TimelineEntry actual = actualEntry(projectId, period, generated, materials, now);
        List<TimelineEntry> entries = new ArrayList<>();
        entries.add(actual);
        forecastEntry(projectId, period.next(), generated.next(), now).ifPresent(entries::add);
        forecastEntry(projectId, period.next().next(), generated.afterNext(), now).ifPresent(entries::add);
        try {
            timelineEntryRepository.saveAll(entries);
        } catch (DataIntegrityViolationException e) {
            throw new TimelineEntryAlreadyExistsException(projectId, period.start(), e);
        }
        return actual;
    }

    private TimelineEntry actualEntry(Long projectId, TimelinePeriod period,
            GeneratedTimelineEntry generated, PeriodMaterials materials, Instant now) {
        TimelineCounts counts = new TimelineCounts(
                materials.meetingCount(),
                generated.decisionCount(),
                materials.appliedRevisionCount(),
                generated.openIssueCount(),
                generated.resolvedCount());
        // 근거 링크는 요약(ACTUAL)에만 붙는다 — 이 구간에서 실제로 일어난 일만 가리킬 수 있다.
        TimelineContent content = new TimelineContent(
                generated.headline(), generated.body(), toJson(materials.links()));

        return findEntry(projectId, period, EntryKind.ACTUAL)
                .map(entry -> {
                    entry.regenerate(content, counts, now);
                    return entry;
                })
                .orElseGet(() -> TimelineEntry.create(
                        projectId, period, EntryKind.ACTUAL, content, counts, now));
    }

    /**
     * 미래 칸 하나. 셋 중 하나로 끝난다.
     *
     * <ul>
     *   <li>제안이 없다 → 만들지 않는다. 근거가 없어 제안을 못 한 것이라 빈 칸이 맞다.</li>
     *   <li>이미 도래한 구간의 제안이 있다 → <b>손대지 않는다.</b> 그게 채점의 기준선이다.</li>
     *   <li>그 밖 → 최신 제안으로 갈아끼운다. 2주 전 제안보다 지난주 회의를 반영한 쪽이 낫다.</li>
     * </ul>
     *
     * <p>제안 칸에는 셀 것이 없어 숫자가 전부 0 이고 근거 링크도 없다 — 아직 일어나지 않은 일이라
     * 걸 회의록도 바뀐 문서도 없다. 개수는 본문에 든 제안 수로 화면이 센다.
     */
    private Optional<TimelineEntry> forecastEntry(Long projectId, TimelinePeriod period,
            ForecastGroup group, Instant now) {
        if (group == null) {
            return Optional.empty();
        }
        TimelineContent content = TimelineContent.forecast(group.headline(), group.body());
        TimelineEntry existing = findEntry(projectId, period, EntryKind.FORECAST).orElse(null);
        if (existing == null) {
            return Optional.of(TimelineEntry.create(
                    projectId, period, EntryKind.FORECAST, content, TimelineCounts.none(), now));
        }
        if (existing.isFrozenAt(now)) {
            return Optional.empty();
        }
        existing.regenerate(content, TimelineCounts.none(), now);
        return Optional.of(existing);
    }

    private Optional<TimelineEntry> findEntry(Long projectId, TimelinePeriod period, EntryKind kind) {
        return timelineEntryRepository
                .findByProjectIdAndPeriodStartAndKind(projectId, period.start(), kind);
    }

    private void requireMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }

    /** 회의록이 있는 회의 하나와 그 회의록. 링크는 회의를 가리키고, AI 에는 회의록만 간다. */
    private record RecordedMeeting(PeriodMeeting meeting, PeriodMinutes minutes) {

        Long id() {
            return meeting.id();
        }

        String title() {
            return meeting.title();
        }

        TimelineMeetingNote note() {
            return new TimelineMeetingNote(minutes.title(), minutes.content());
        }
    }

    /**
     * AI 에 보낼 재료와 근거 링크.
     *
     * <p>회의 수와 문서 변경 수는 AI 응답에 없어서 우리가 세어 두는 값인데, <b>세는 대상이 링크에
     * 담긴 목록 그 자체</b>라 따로 들고 다니지 않는다.
     */
    private record PeriodMaterials(TimelinePeriodInput input, TimelineLinks links) {

        int meetingCount() {
            return links.meetings().size();
        }

        int appliedRevisionCount() {
            return links.documents().size();
        }
    }
}
