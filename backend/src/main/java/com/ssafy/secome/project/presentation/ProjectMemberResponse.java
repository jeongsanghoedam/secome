package com.ssafy.secome.project.presentation;

import com.ssafy.secome.member.application.MemberResult;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectRole;
import java.time.Instant;

public record ProjectMemberResponse(
        Long projectId,
        Long memberId,
        String name,
        String profileImageUrl,
        ProjectRole role,
        Instant joinedAt
) {

    public static ProjectMemberResponse from(ProjectMember projectMember, MemberResult profile) {
        return new ProjectMemberResponse(
                projectMember.getProjectId(),
                projectMember.getMemberId(),
                profile.name(),
                profile.profileImageUrl(),
                projectMember.getRole(),
                projectMember.getJoinedAt()
        );
    }
}
