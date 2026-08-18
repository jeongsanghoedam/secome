package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record MeetingDetailResult(
        Long id,
        Long projectId,
        String title,
        Instant startAt,
        String status,
        Instant endedAt,
        Long hostId,
        String hostName,
        List<Participant> participants
) {

    public record Participant(Long memberId, String name, ParticipantRole role, String profileImageUrl) {
    }

    public static MeetingDetailResult of(
            Meeting meeting,
            List<MeetingParticipant> participants,
            Map<Long, MemberProfile> profiles
    ) {
        List<Participant> participantViews = participants.stream()
                .map(p -> {
                    MemberProfile profile = profiles.get(p.getMemberId());
                    String name = profile != null ? profile.name() : null;
                    String profileImageUrl = profile != null ? profile.profileImageUrl() : null;
                    return new Participant(p.getMemberId(), name, p.getRole(), profileImageUrl);
                })
                .toList();
        Optional<Long> hostId = participants.stream()
                .filter(p -> p.getRole() == ParticipantRole.HOST)
                .map(MeetingParticipant::getMemberId)
                .findFirst();

        return new MeetingDetailResult(
                meeting.getId(),
                meeting.getProjectId(),
                meeting.getTitle(),
                meeting.getStartAt(),
                status(meeting),
                meeting.getEndedAt(),
                hostId.orElse(null),
                hostId.map(id -> profiles.get(id) != null ? profiles.get(id).name() : null).orElse(null),
                participantViews
        );
    }

    private static String status(Meeting meeting) {
        if (meeting.isCanceled()) {
            return "CANCELED";
        }
        if (meeting.isEnded()) {
            return "ENDED";
        }
        if (meeting.isEnding()) {
            return "ENDING";
        }
        return "SCHEDULED";
    }
}
