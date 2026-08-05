package com.ssafy.secome.minutes.presentation;

import com.ssafy.secome.minutes.application.UpdateMeetingMinutesCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateMeetingMinutesRequest(
        @NotBlank(message = "제목은 필수 입력값입니다.")
        String title,

        // 본문 저장 포맷은 마크다운 하나다(ADR 0017) — 태그로 시작하는 HTML 본문은 경계에서 거른다.
        @NotBlank(message = "본문은 필수 입력값입니다.")
        @Pattern(regexp = "(?s)(?!\\s*<[a-zA-Z!/]).*", message = "본문은 마크다운이어야 합니다. HTML 은 저장할 수 없습니다.")
        String content) {

    public UpdateMeetingMinutesCommand toCommand(Long meetingId, Long requesterId) {
        return new UpdateMeetingMinutesCommand(meetingId, requesterId, title, content);
    }
}
