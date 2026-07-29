package com.ssafy.secome.minutes.application;

import com.ssafy.secome.minutes.domain.MeetingMinutes;
import java.time.Instant;

public record MeetingMinutesResult(
        Long minutesId,
        Long meetingId,
        String title,
        String content,
        Long authorId,
        Instant updatedAt) {

    public static MeetingMinutesResult from(MeetingMinutes minutes) {
        return new MeetingMinutesResult(
                minutes.getId(),
                minutes.getMeetingId(),
                minutes.getTitle(),
                minutes.getContent(),
                minutes.getAuthorId(),
                minutes.getUpdatedAt());
    }
}
