package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.meeting.domain.Session;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public record MeetingSummary(
        Long id,
        String title,
        Instant startAt,
        /** 종료 완료 시각. 진행 중·예정 회의 목록에서는 null 이다. */
        Instant endedAt,
        int totalDurationMinutes,
        String hostName,
        int participantCount,
        List<String> topics
) {

    public static MeetingSummary of(
            Meeting meeting,
            List<Session> sessions,
            List<MeetingParticipant> participants,
            Map<Long, String> hostNames
    ) {
        List<Session> ordered = sessions.stream()
                .sorted(Comparator.comparing(Session::getId))
                .toList();

        return new MeetingSummary(
                meeting.getId(),
                meeting.getTitle(),
                meeting.getStartAt(),
                meeting.getEndedAt(),
                ordered.stream().mapToInt(Session::getDurationMinutes).sum(),
                hostName(participants, hostNames),
                participants.size(),
                ordered.stream().map(Session::getTopic).toList());
    }

    private static String hostName(List<MeetingParticipant> participants, Map<Long, String> hostNames) {
        return participants.stream()
                .filter(participant -> participant.getRole() == ParticipantRole.HOST)
                .map(MeetingParticipant::getMemberId)
                .findFirst()
                .map(hostNames::get)
                .orElse(null);
    }
}
