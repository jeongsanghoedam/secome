package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.ConnectedMember;
import java.time.Instant;
import java.util.List;

public record ConnectedMembersResponse(List<ConnectedMemberView> connectedMembers) {

    public record ConnectedMemberView(
            Long participantId, Long memberId, String role,
            boolean micEnabled, boolean camEnabled, Instant connectedAt,
            String name, String email, String profileUrl) {
    }

    public static ConnectedMembersResponse from(List<ConnectedMember> results) {
        return new ConnectedMembersResponse(results.stream()
                .map(r -> new ConnectedMemberView(
                        r.participantId(), r.memberId(), r.role().name(),
                        r.micEnabled(), r.camEnabled(), r.connectedAt(),
                        r.name(), r.email(), r.profileImageUrl()))
                .toList());
    }
}
