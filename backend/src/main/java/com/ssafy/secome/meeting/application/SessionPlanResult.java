package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Session;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

public record SessionPlanResult(Instant startAt, Instant endAt, List<SessionResult> sessions) {

    public static SessionPlanResult of(Instant startAt, List<Session> sessions) {
        int totalMinutes = sessions.stream().mapToInt(Session::getDurationMinutes).sum();
        Instant endAt = startAt.plus(Duration.ofMinutes(totalMinutes));
        List<SessionResult> results = sessions.stream()
                .map(SessionResult::from)
                .toList();
        return new SessionPlanResult(startAt, endAt, results);
    }
}
