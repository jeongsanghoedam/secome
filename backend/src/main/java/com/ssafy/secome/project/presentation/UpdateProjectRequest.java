package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.UpdateProjectCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProjectRequest(
        @NotBlank @Size(max = 150) String projectName,
        String description) {

    public UpdateProjectCommand toCommand(Long projectId, Long requesterId) {
        return new UpdateProjectCommand(projectId, requesterId, projectName, description);
    }
}
