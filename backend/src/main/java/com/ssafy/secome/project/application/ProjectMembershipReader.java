package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import java.util.List;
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

    /** 이 프로젝트의 멤버 전원. 알림 발송 대상을 집을 때 쓴다. */
    public List<Long> memberIds(Long projectId) {
        return projectMemberRepository.findMemberIdsByProjectId(projectId);
    }
}
