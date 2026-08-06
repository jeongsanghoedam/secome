package com.ssafy.secome.minutes.application;

import com.ssafy.secome.minutes.domain.MeetingMinutes;
import com.ssafy.secome.minutes.domain.MeetingMinutesRepository;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 다른 도메인(timeline)이 회의록 본문을 읽는 경계.
 *
 * <p>{@code MeetingMinutesService} 를 쓰지 않는 이유는 그쪽이 회의 하나씩 권한을 확인하며 읽기
 * 때문이다. 연혁은 이미 프로젝트 멤버임을 확인한 뒤 한 주치를 한 번에 읽어서, 그 경로로 가면
 * 회의 수만큼 조회가 나간다.
 */
@Component
@RequiredArgsConstructor
public class MeetingMinutesReader {

    private final MeetingMinutesRepository meetingMinutesRepository;

    /**
     * 주어진 회의들의 회의록. 회의록이 없는 회의는 결과에서 빠지므로,
     * <b>부르는 쪽은 돌아온 것만 세면 "회의록 있는 회의" 가 된다.</b>
     * 휴지통에 있는 회의록도 빠진다({@code @SQLRestriction}).
     */
    public List<PeriodMinutes> ofMeetings(Collection<Long> meetingIds) {
        if (meetingIds.isEmpty()) {
            return List.of();
        }
        return meetingMinutesRepository.findByMeetingIdIn(meetingIds).stream()
                .map(MeetingMinutesReader::toPeriodMinutes)
                .toList();
    }

    private static PeriodMinutes toPeriodMinutes(MeetingMinutes minutes) {
        return new PeriodMinutes(minutes.getMeetingId(), minutes.getTitle(), minutes.getContent());
    }
}
