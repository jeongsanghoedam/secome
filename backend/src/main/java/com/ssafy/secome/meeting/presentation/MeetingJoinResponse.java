package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.MeetingJoinResult;

public record MeetingJoinResponse(Long meetingId, String livekitUrl, String accessToken, String role) {

    public static MeetingJoinResponse from(MeetingJoinResult result) {
        return new MeetingJoinResponse(
                result.meetingId(), result.livekitUrl(), result.accessToken(), result.role().name());
    }
}
