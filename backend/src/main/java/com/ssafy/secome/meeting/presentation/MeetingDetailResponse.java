package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.MeetingDetailResult;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import java.time.Instant;
import java.util.List;

public record MeetingDetailResponse(
        Long id,
        Long projectId,
        String title,
        Instant startAt,
        String status,
        Instant endedAt,
        Long hostId,
        String hostName,
        List<ParticipantView> participants
) {

    public record ParticipantView(Long memberId, String name, ParticipantRole role, String profileImageUrl) {
    }

    public static MeetingDetailResponse from(MeetingDetailResult result) {
        return new MeetingDetailResponse(
                result.id(), result.projectId(), result.title(), result.startAt(),
                result.status(), result.endedAt(), result.hostId(), result.hostName(),
                result.participants().stream()
                        .map(p -> new ParticipantView(p.memberId(), p.name(), p.role(), p.profileImageUrl()))
                        .toList());
    }
}
