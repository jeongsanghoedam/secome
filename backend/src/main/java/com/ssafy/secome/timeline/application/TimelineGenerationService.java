package com.ssafy.secome.timeline.application;

import com.ssafy.secome.ai.application.ForecastGroup;
import com.ssafy.secome.ai.application.GeneratedTimelineEntry;
import com.ssafy.secome.ai.application.TimelineEntryAiService;
import com.ssafy.secome.ai.application.TimelineMeetingNote;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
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

    /**
     * 주간 배치가 부른다.
     *
     * <p>이미 만들어 둔 요약은 <b>다시 만들지 않는다.</b> 지난 구간을 또 요약해 봐야 결과가 거의
     * 같은데 AI 호출만 나간다. 회의록이 없는 주도 그냥 건너뛴다 — 회의 없는 주는 흔하고 오류가 아니다.
     *
     * @return 만들었으면 true, 건너뛰었으면 false
     */
    public boolean generate(Long projectId, TimelinePeriod period, Instant now) {
        if (findEntry(projectId, period, EntryKind.ACTUAL).isPresent()) {
            return false;
        }
        PeriodMaterials materials = collect(projectId, period).orElse(null);
        if (materials == null) {
            return false;
        }
        save(projectId, period, timelineEntryAiService.compose(materials.input()), materials, now);
        return true;
    }

    /**
     * 사람이 "이 주를 다시 만들라" 고 눌렀을 때. 요약을 덮어쓴다.
     *
     * <p>배치와 달리 회의록이 없으면 예외로 알린다 — 아무 일도 안 일어났는데 성공했다고 답하면
     * 사용자가 화면이 왜 그대로인지 알 수 없다.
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
        List<TimelineMeetingNote> notes = notesInMeetingOrder(meetings);
        if (notes.isEmpty()) {
            return Optional.empty();
        }

        List<String> applied =
                documentChangeReader.appliedTitles(projectId, period.startsAt(), period.endsAt());
        List<String> created =
                documentChangeReader.createdTitles(projectId, period.startsAt(), period.endsAt());

        TimelinePeriodInput input = new TimelinePeriodInput(
                period.label(), notes, applied, created, previousBody(projectId, period));
        return Optional.of(new PeriodMaterials(input, notes.size(), applied.size()));
    }

    /**
     * 회의록을 회의가 열린 순서로 세운다. 회의록이 없는 회의는 여기서 빠지므로,
     * <b>남은 개수가 곧 "회의록 있는 회의" 수</b>다 — 연혁이 세는 회의는 그것뿐이다.
     */
    private List<TimelineMeetingNote> notesInMeetingOrder(List<PeriodMeeting> meetings) {
        Map<Long, PeriodMinutes> byMeeting = meetingMinutesReader
                .ofMeetings(meetings.stream().map(PeriodMeeting::id).toList()).stream()
                .collect(Collectors.toMap(PeriodMinutes::meetingId, Function.identity()));

        return meetings.stream()
                .map(meeting -> byMeeting.get(meeting.id()))
                .filter(Objects::nonNull)
                .map(minutes -> new TimelineMeetingNote(minutes.title(), minutes.content()))
                .toList();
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

    /** 요약과 두 제안을 한 번에 넣는다. 반쯤 만들어진 구간을 남기지 않으려는 것이다. */
    private void save(Long projectId, TimelinePeriod period, GeneratedTimelineEntry generated,
            PeriodMaterials materials, Instant now) {
        List<TimelineEntry> entries = new ArrayList<>();
        entries.add(actualEntry(projectId, period, generated, materials, now));
        forecastEntry(projectId, period.next(), generated.next(), now).ifPresent(entries::add);
        forecastEntry(projectId, period.next().next(), generated.afterNext(), now).ifPresent(entries::add);
        timelineEntryRepository.saveAll(entries);
    }

    private TimelineEntry actualEntry(Long projectId, TimelinePeriod period,
            GeneratedTimelineEntry generated, PeriodMaterials materials, Instant now) {
        TimelineCounts counts = new TimelineCounts(
                materials.meetingCount(),
                generated.decisionCount(),
                materials.appliedRevisionCount(),
                generated.openIssueCount(),
                generated.resolvedCount());

        return findEntry(projectId, period, EntryKind.ACTUAL)
                .map(entry -> {
                    entry.regenerate(generated.headline(), generated.body(), counts, now);
                    return entry;
                })
                .orElseGet(() -> TimelineEntry.create(projectId, period, EntryKind.ACTUAL,
                        generated.headline(), generated.body(), counts, now));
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
     * <p>제안 칸에는 셀 것이 없어 숫자가 전부 0 이다 — 개수는 본문에 든 제안 수로 화면이 센다.
     */
    private Optional<TimelineEntry> forecastEntry(Long projectId, TimelinePeriod period,
            ForecastGroup group, Instant now) {
        if (group == null) {
            return Optional.empty();
        }
        TimelineEntry existing = findEntry(projectId, period, EntryKind.FORECAST).orElse(null);
        if (existing == null) {
            return Optional.of(TimelineEntry.create(projectId, period, EntryKind.FORECAST,
                    group.headline(), group.body(), TimelineCounts.none(), now));
        }
        if (existing.isFrozenAt(now)) {
            return Optional.empty();
        }
        existing.regenerate(group.headline(), group.body(), TimelineCounts.none(), now);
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

    /** AI 에 보낼 재료와, 응답에 없어서 우리가 세어 둬야 하는 숫자 둘. */
    private record PeriodMaterials(TimelinePeriodInput input, int meetingCount, int appliedRevisionCount) {
    }
}
