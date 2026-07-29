package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectRole;
import java.time.Instant;

public record ProjectResponse(Long projectId, String projectName, String description, ProjectRole role, Instant createdAt) {

    // role은 Project 엔티티가 모르는 정보(호출자와 프로젝트의 관계)라 인자로 받는다.
    // 항상 LEADER를 하드코딩하면, 이 메서드를 리더가 아닌 호출자 응답에 쓰는 순간 조용히 틀린 값이 나간다.
    public static ProjectResponse from(Project project, ProjectRole role) {
        return new ProjectResponse(
                project.getId(),
                project.getProjectName(),
                project.getDescription(),
                role,
                project.getCreatedAt()
        );
    }
}
