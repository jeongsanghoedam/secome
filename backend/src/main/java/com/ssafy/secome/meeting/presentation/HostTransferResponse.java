package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.HostTransferResult;

public record HostTransferResponse(Long participantId, String role) {

    public static HostTransferResponse from(HostTransferResult result) {
        return new HostTransferResponse(result.participantId(), result.role().name());
    }
}
