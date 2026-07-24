package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.ParticipantRole;

public record MeetingJoinResult(Long meetingId, String livekitUrl, String accessToken, ParticipantRole role) {
}
