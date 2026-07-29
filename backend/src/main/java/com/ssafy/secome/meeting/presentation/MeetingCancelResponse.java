package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.MeetingCancelResult;
import java.time.Instant;

public record MeetingCancelResponse(Long meetingId, String status, Instant canceledAt) {

    public static MeetingCancelResponse from(MeetingCancelResult result) {
        return new MeetingCancelResponse(result.meetingId(), "CANCELED", result.canceledAt());
    }
}
