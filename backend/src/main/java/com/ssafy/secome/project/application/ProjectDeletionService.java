package com.ssafy.secome.project.application;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.project.domain.ProjectInterviewAnswerRepository;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectDeletionService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectInterviewAnswerRepository projectInterviewAnswerRepository;
    private final ProjectMemberService projectMemberService;

    // 리더가 프로젝트를 삭제한다. project_member, project_interview_answer까지만 함께 지움 (meeting/document는 범위 밖, 별도 이슈에서 처리)
    @Transactional
    public void deleteProject(Long projectId, Long requesterId) {
        if (!projectRepository.existsById(projectId)) {
            throw new NotFoundException("존재하지 않는 프로젝트입니다: " + projectId);
        }
        projectMemberService.requireLeader(projectId, requesterId);

        projectMemberRepository.deleteAllByProjectId(projectId);
        projectInterviewAnswerRepository.deleteAllByProjectId(projectId);
        projectRepository.deleteById(projectId);
    }
}
