package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.AddProjectMemberCommand;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AddProjectMemberRequest(@NotEmpty List<@NotNull Long> memberIds) {

    public AddProjectMemberCommand toCommand(Long projectId, Long requesterId) {
        return new AddProjectMemberCommand(projectId, requesterId, memberIds);
    }
}
