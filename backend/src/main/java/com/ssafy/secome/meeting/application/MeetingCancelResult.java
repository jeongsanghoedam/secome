package com.ssafy.secome.meeting.application;

import java.time.Instant;

public record MeetingCancelResult(Long meetingId, Instant canceledAt) {
}
