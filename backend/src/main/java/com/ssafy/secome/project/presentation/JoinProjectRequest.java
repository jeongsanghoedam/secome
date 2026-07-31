package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.JoinProjectCommand;
import jakarta.validation.constraints.NotBlank;

public record JoinProjectRequest(@NotBlank String inviteCode) {

    // 합류 대상은 항상 요청자 본인이라 memberId 를 본문으로 받지 않는다
    public JoinProjectCommand toCommand(Long requesterId) {
        return new JoinProjectCommand(inviteCode, requesterId);
    }
}
