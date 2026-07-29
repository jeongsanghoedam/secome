package com.ssafy.secome.minutes.presentation;

import com.ssafy.secome.ai.infrastructure.TranscriptInput;
import com.ssafy.secome.minutes.application.GenerateMeetingMinutesCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record GenerateMeetingMinutesRequest(
        @NotEmpty(message = "STT 발화 기록은 최소 1개 이상이어야 합니다.")
        @Valid
        List<TranscriptView> transcripts) {

    public record TranscriptView(
            @NotBlank String speaker,
            @NotBlank String content,
            @NotBlank String spokenAt) {
    }

    public GenerateMeetingMinutesCommand toCommand(Long meetingId, Long requesterId) {
        List<TranscriptInput> inputs = transcripts.stream()
                .map(t -> new TranscriptInput(t.speaker(), t.content(), t.spokenAt()))
                .toList();
        return new GenerateMeetingMinutesCommand(meetingId, requesterId, inputs);
    }
}
