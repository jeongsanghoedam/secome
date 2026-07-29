package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectUpdateService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberService projectMemberService;

    // 리더가 프로젝트 이름/설명을 수정한다. 프로젝트 존재 → 리더 권한 순으로 검증
    // (ProjectDeletionService와 같은 순서: "없는 프로젝트"와 "권한 없음"을 구분해서 알려주기 위함)
    @Transactional
    public Project updateProject(UpdateProjectCommand command) {
        Project project = projectRepository.findById(command.projectId())
                .orElseThrow(() -> new ProjectNotFoundException(command.projectId()));

        projectMemberService.requireLeader(command.projectId(), command.requesterId());

        // project는 이 트랜잭션 안에서 조회한 영속(managed) 엔티티라, update()로 필드만
        // 바꿔주면 커밋 시점에 JPA가 변경을 감지해 알아서 UPDATE 쿼리를 날린다(더티 체킹).
        // 그래서 save()를 따로 호출하지 않는다.
        project.update(command.projectName(), command.description());
        return project;
    }
}
