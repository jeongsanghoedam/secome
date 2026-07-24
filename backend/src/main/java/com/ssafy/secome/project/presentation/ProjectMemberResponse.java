package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectRole;
import java.time.Instant;

public record ProjectMemberResponse(Long projectId, Long memberId, ProjectRole role, Instant joinedAt) {

    public static ProjectMemberResponse from(ProjectMember projectMember) {
        return new ProjectMemberResponse(
                projectMember.getProjectId(),
                projectMember.getMemberId(),
                projectMember.getRole(),
                projectMember.getJoinedAt()
        );
    }
}
