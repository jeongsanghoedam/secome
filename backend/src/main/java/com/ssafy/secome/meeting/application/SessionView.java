package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Session;
import java.util.List;

public record SessionView(Long id, String topic, int durationMinutes, List<String> goals) {

    public static SessionView from(Session session) {
        return new SessionView(
                session.getId(),
                session.getTopic(),
                session.getDurationMinutes(),
                session.getGoals()
        );
    }
}
