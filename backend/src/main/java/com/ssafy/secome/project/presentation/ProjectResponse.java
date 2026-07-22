package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectRole;
import java.time.Instant;

public record ProjectResponse(Long projectId, String projectName, String description, ProjectRole role, Instant createdAt) {

    public static ProjectResponse from(Project project) {
        return new ProjectResponse(
                project.getId(),
                project.getProjectName(),
                project.getDescription(),
                ProjectRole.LEADER,
                project.getCreatedAt()
        );
    }
}
