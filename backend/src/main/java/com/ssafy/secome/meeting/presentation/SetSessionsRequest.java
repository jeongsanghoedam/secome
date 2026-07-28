package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.SetSessionsCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SetSessionsRequest(
        @NotEmpty @Valid List<Item> sessions
) {

    public SetSessionsCommand toCommand(Long meetingId, Long requesterId) {
        List<SetSessionsCommand.Item> items = sessions.stream()
                .map(item -> new SetSessionsCommand.Item(item.topic(), item.durationMinutes(), item.goals()))
                .toList();
        return new SetSessionsCommand(meetingId, requesterId, items);
    }

    public record Item(
            @NotBlank String topic,
            @Min(3) int durationMinutes,
            @NotEmpty @Size(max = 10) List<@NotBlank String> goals
    ) {
    }
}
