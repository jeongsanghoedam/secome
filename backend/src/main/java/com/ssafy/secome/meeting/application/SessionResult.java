package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Session;
import java.time.Instant;
import java.util.List;

public record SessionResult(
        Long id,
        String topic,
        int durationMinutes,
        List<String> goals,
        String status,
        Instant startedAt,
        Instant endedAt
) {

    public static SessionResult from(Session session) {
        return new SessionResult(
                session.getId(),
                session.getTopic(),
                session.getDurationMinutes(),
                List.copyOf(session.getGoals()),
                session.getStatus().name(),
                session.getStartedAt(),
                session.getEndedAt()
        );
    }
}
