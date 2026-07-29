package com.ssafy.secome.minutes.application;

import com.ssafy.secome.ai.application.TranscriptInput;
import java.util.List;

public record GenerateMeetingMinutesCommand(
        Long meetingId,
        Long requesterId,
        List<TranscriptInput> transcripts) {
}
