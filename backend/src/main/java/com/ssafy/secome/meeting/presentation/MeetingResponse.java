package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import java.time.Instant;
import java.util.List;

public record MeetingResponse(
        Long id,
        Long teamId,
        String title,
        Instant startAt,
        Instant endAt,
        List<Participant> participants,
        List<SessionResponse> sessions
) {

    public record Participant(Long memberId, ParticipantRole role) {
    }

    public record SessionResponse(String topic, int durationMinutes, List<String> goals) {
    }

    public static MeetingResponse from(Meeting meeting) {
        List<Participant> participants = meeting.getParticipants().stream()
                .map(participant -> new Participant(participant.getMemberId(), participant.getRole()))
                .toList();

        List<SessionResponse> sessions = meeting.getSessions().stream()
                .map(session -> new SessionResponse(session.getTopic(), session.getDurationMinutes(), session.getGoals()))
                .toList();

        return new MeetingResponse(
                meeting.getId(), meeting.getTeamId(), meeting.getTitle(),
                meeting.getStartAt(), meeting.getEndAt(),
                participants, sessions);
    }
}
