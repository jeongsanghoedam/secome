package com.ssafy.secome.meeting.application;

import java.util.List;

public record SetSessionsCommand(Long meetingId, Long requesterId, List<Item> sessions) {

    public record Item(String topic, int durationMinutes, List<String> goals) {
    }
}
