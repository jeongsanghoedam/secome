package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.ProjectMemberSummary;

public record ProjectMemberListResponse(
        Long memberId,
        String email,
        String name,
        String profileImageUrl,
        String role,
        boolean online
) {
    public static ProjectMemberListResponse from(ProjectMemberSummary member) {
        return new ProjectMemberListResponse(
                member.memberId(),
                member.email(),
                member.name(),
                member.profileImageUrl(),
                member.role().name(),
                member.online()
        );
    }
}
