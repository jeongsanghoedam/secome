package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProjectMembershipReader {

    private final ProjectMemberRepository projectMemberRepository;

    public boolean isMember(Long projectId, Long memberId) {
        return projectMemberRepository.existsByProjectIdAndMemberId(projectId, memberId);
    }

    public boolean isLeader(Long projectId, Long memberId) {
        return projectMemberRepository.existsByProjectIdAndMemberIdAndRole(projectId, memberId, ProjectRole.LEADER);
    }
}
