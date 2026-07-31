package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.SessionResult;
import java.time.Instant;
import java.util.List;

public record SessionResponse(
        Long id,
        String topic,
        int durationMinutes,
        List<String> goals,
        String status,
        Instant startedAt,
        Instant endedAt
) {

    public static SessionResponse from(SessionResult result) {
        return new SessionResponse(
                result.id(),
                result.topic(),
                result.durationMinutes(),
                result.goals(),
                result.status(),
                result.startedAt(),
                result.endedAt());
    }
}
