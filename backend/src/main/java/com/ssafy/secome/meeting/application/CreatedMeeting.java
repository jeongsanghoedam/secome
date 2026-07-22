package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.ParticipantRole;
import java.time.Instant;
import java.util.List;

public record CreatedMeeting(
        Long id,
        Long projectId,
        String title,
        Instant startAt,
        List<Participant> participants
) {

    public record Participant(Long memberId, ParticipantRole role) {
    }
}
