package com.ssafy.secome.minutes.application;

public record UpdateMeetingMinutesCommand(
        Long meetingId,
        Long requesterId,
        String title,
        String content) {
}
