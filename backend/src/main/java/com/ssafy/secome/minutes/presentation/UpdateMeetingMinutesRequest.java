package com.ssafy.secome.minutes.presentation;

import com.ssafy.secome.minutes.application.UpdateMeetingMinutesCommand;
import jakarta.validation.constraints.NotBlank;

public record UpdateMeetingMinutesRequest(
        @NotBlank(message = "제목은 필수 입력값입니다.")
        String title,

        @NotBlank(message = "본문은 필수 입력값입니다.")
        String content) {

    public UpdateMeetingMinutesCommand toCommand(Long meetingId, Long requesterId) {
        return new UpdateMeetingMinutesCommand(meetingId, requesterId, title, content);
    }
}
