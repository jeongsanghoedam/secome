package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import java.time.Instant;
import java.util.List;

public record MeetingResponse(
        Long id,
        Long teamId,
        String title,
        Instant startAt,
        List<Participant> participants
) {

    public record Participant(Long memberId, ParticipantRole role) {
    }

    public static MeetingResponse from(Meeting meeting, List<MeetingParticipant> participants) {
        List<Participant> participantViews = participants.stream()
                .map(participant -> new Participant(participant.getMemberId(), participant.getRole()))
                .toList();

        return new MeetingResponse(
                meeting.getId(), meeting.getTeamId(), meeting.getTitle(),
                meeting.getStartAt(), participantViews);
    }
}
