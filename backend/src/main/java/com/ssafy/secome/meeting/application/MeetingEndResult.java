package com.ssafy.secome.meeting.application;

import java.time.Instant;

public record MeetingEndResult(Long meetingId, Instant endedAt) {
}
