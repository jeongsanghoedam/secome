package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.CreatedMeeting;
import java.time.Instant;
import java.util.List;

public record MeetingResponse(
        Long id,
        Long teamId,
        String title,
        Instant startAt,
        List<CreatedMeeting.Participant> participants
) {

    public static MeetingResponse from(CreatedMeeting created) {
        return new MeetingResponse(
                created.id(), created.teamId(), created.title(), created.startAt(), created.participants());
    }
}
