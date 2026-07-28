package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.ParticipantRole;
import java.time.Instant;

public record ConnectedMember(
        Long participantId,
        Long memberId,
        ParticipantRole role,
        boolean micEnabled,
        boolean camEnabled,
        Instant connectedAt,
        String name,
        String email,
        String profileImageUrl) {
}
