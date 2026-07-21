package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Session;
import java.util.List;

public record SessionResult(Long id, String topic, int durationMinutes, List<String> goals) {

    public static SessionResult from(Session session) {
        return new SessionResult(
                session.getId(),
                session.getTopic(),
                session.getDurationMinutes(),
                session.getGoals()
        );
    }
}
