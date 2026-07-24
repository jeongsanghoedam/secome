package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProjectMembershipReader {

    private final ProjectMemberRepository projectMemberRepository;

    public boolean isMember(Long projectId, Long memberId) {
        return projectMemberRepository.existsByProjectIdAndMemberId(projectId, memberId);
    }
}
