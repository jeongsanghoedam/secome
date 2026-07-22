package com.ssafy.secome.project.application;

import com.ssafy.secome.meeting.application.TeamMembershipReader;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProjectMembershipReaderImpl implements TeamMembershipReader {

    private final ProjectMemberRepository projectMemberRepository;

    @Override
    public boolean isMember(Long teamId, Long memberId) {
        return projectMemberRepository.existsByProjectIdAndMemberId(teamId, memberId);
    }
}
