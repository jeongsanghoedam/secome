package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.ParticipantStatus;
import java.time.Instant;
import java.util.List;

public record ParticipantsResponse(List<ParticipantView> participants) {

    public record ParticipantView(
            Long participantId, Long userId, String role,
            boolean micEnabled, boolean camEnabled, Instant connectedAt) {
    }

    public static ParticipantsResponse from(List<ParticipantStatus> results) {
        return new ParticipantsResponse(results.stream()
                .map(r -> new ParticipantView(
                        r.participantId(), r.userId(), r.role().name(),
                        r.micEnabled(), r.camEnabled(), r.connectedAt()))
                .toList());
    }
}
