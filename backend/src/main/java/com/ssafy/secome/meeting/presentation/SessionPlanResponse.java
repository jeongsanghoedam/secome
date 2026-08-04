package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.SessionPlanResult;
import java.time.Instant;
import java.util.List;

public record SessionPlanResponse(Instant startAt, Instant endAt, List<SessionResponse> sessions) {

    public static SessionPlanResponse from(SessionPlanResult result) {
        return new SessionPlanResponse(
                result.startAt(),
                result.endAt(),
                result.sessions().stream()
                        .map(SessionResponse::from)
                        .toList());
    }
}
