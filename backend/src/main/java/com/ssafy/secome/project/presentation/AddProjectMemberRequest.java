package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.AddProjectMemberCommand;
import jakarta.validation.constraints.NotNull;

public record AddProjectMemberRequest(@NotNull Long memberId) {

    public AddProjectMemberCommand toCommand(Long projectId, Long requesterId) {
        return new AddProjectMemberCommand(projectId, requesterId, memberId);
    }
}
