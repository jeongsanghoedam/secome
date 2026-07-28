package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.ProjectMemberSummary;
import com.ssafy.secome.project.domain.ProjectRole;

public record ProjectMemberListResponse(
        Long memberId,
        String email,
        String name,
        String profileImageUrl,
        ProjectRole role
) {
    public static ProjectMemberListResponse from(ProjectMemberSummary member) {
        return new ProjectMemberListResponse(
                member.memberId(),
                member.email(),
                member.name(),
                member.profileImageUrl(),
                member.role()
        );
    }
}
