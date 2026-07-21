package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.CreateMeetingCommand;
import com.ssafy.secome.meeting.application.CreateMeetingCommand.SessionCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public record CreateMeetingRequest(
        @NotNull Long teamId,
        @NotBlank String title,
        @NotNull Instant startAt,
        @NotEmpty Set<Long> participantMemberIds,
        @NotEmpty @Valid List<SessionRequest> sessions
) {

    public record SessionRequest(
            @NotBlank String topic,
            @NotNull @Min(1) Integer durationMinutes,
            @NotEmpty List<@NotBlank String> goals
    ) {
    }

    public CreateMeetingCommand toCommand(Long hostId) {
        List<SessionCommand> sessionCommands = sessions.stream()
                .map(session -> new SessionCommand(session.topic(), session.durationMinutes(), session.goals()))
                .toList();
        return new CreateMeetingCommand(teamId, hostId, title, startAt, participantMemberIds, sessionCommands);
    }
}
