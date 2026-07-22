package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.CreateMeetingCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Set;

public record CreateMeetingRequest(
        @NotNull Long projectId,
        @NotBlank String title,
        @NotNull Instant startAt,
        @NotEmpty Set<Long> participantMemberIds
) {

    public CreateMeetingCommand toCommand(Long hostId) {
        return new CreateMeetingCommand(projectId, hostId, title, startAt, participantMemberIds);
    }
}
