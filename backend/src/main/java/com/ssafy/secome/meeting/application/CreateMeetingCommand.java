package com.ssafy.secome.meeting.application;

import java.time.Instant;
import java.util.Set;

public record CreateMeetingCommand(
        Long projectId,
        Long hostId,
        String title,
        Instant startAt,
        Set<Long> participantMemberIds
) {
}
