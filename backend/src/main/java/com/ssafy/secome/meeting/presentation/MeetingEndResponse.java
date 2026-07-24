package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.MeetingEndResult;
import java.time.Instant;

public record MeetingEndResponse(Long meetingId, String status, Instant endedAt) {

    public static MeetingEndResponse from(MeetingEndResult result) {
        return new MeetingEndResponse(result.meetingId(), "ENDED", result.endedAt());
    }
}
