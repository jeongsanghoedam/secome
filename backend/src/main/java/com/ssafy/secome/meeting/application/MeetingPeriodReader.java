package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 다른 도메인(timeline)이 기간으로 회의를 읽는 경계.
 *
 * <p>기간을 {@code Instant} 두 개로 받는다 — 무엇이 한 구간인지는 부르는 쪽의 규칙이라
 * 여기서 알 필요가 없고, 알면 의존이 거꾸로 흐른다.
 */
@Component
@RequiredArgsConstructor
public class MeetingPeriodReader {

    private final MeetingRepository meetingRepository;

    /** {@code [from, to)} 사이에 시작한 회의를 시작 순서대로. 없으면 빈 목록. */
    public List<PeriodMeeting> startedIn(Long projectId, Instant from, Instant to) {
        return meetingRepository.findByProjectIdStartedIn(projectId, from, to).stream()
                .map(MeetingPeriodReader::toPeriodMeeting)
                .toList();
    }

    private static PeriodMeeting toPeriodMeeting(Meeting meeting) {
        return new PeriodMeeting(meeting.getId(), meeting.getTitle(), meeting.getStartAt());
    }
}
