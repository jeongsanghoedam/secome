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
        int totalDurationMinutes,
        String hostName,
        int participantCount,
        List<String> topics
) {

    private static final String UNKNOWN_HOST = "미정";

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
                .map(hostId -> hostNames.getOrDefault(hostId, UNKNOWN_HOST))
                .orElse(UNKNOWN_HOST);
    }
}
