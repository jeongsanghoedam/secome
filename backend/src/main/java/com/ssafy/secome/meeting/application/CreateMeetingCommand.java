package com.ssafy.secome.meeting.application;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public record CreateMeetingCommand(
        Long teamId,
        Long hostId,
        String title,
        Instant startAt,
        Set<Long> participantMemberIds,
        List<SessionCommand> sessions
) {

    public record SessionCommand(String topic, int durationMinutes, List<String> goals) {
    }
}
