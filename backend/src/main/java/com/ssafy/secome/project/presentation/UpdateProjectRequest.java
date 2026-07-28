package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.UpdateProjectCommand;
import jakarta.validation.constraints.NotBlank;

public record UpdateProjectRequest(
        @NotBlank String projectName,
        String description) {

    public UpdateProjectCommand toCommand(Long projectId, Long requesterId) {
        return new UpdateProjectCommand(projectId, requesterId, projectName, description);
    }
}
