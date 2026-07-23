package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.ParticipantRole;

public record HostTransferResult(Long participantId, ParticipantRole role) {
}
