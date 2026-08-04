package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import com.ssafy.secome.support.storage.FileStorage;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectQueryService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final FileStorage fileStorage;

    // 내가 속한 프로젝트 목록을, 각 프로젝트에서의 내 역할과 함께 조회
    @Transactional(readOnly = true)
    public List<MyProjectResult> findMyProjects(Long memberId) {
        List<ProjectMember> memberships = projectMemberRepository.findByMemberId(memberId);

        Map<Long, ProjectRole> roleByProjectId = memberships.stream()
                .collect(Collectors.toMap(ProjectMember::getProjectId, ProjectMember::getRole));

        List<Project> projects = projectRepository.findAllById(roleByProjectId.keySet());

        return projects.stream()
                .map(project -> new MyProjectResult(
                        project.getId(),
                        project.getProjectName(),
                        roleByProjectId.get(project.getId()),
                        imageUrl(project)
                ))
                .toList();
    }

    // 프로젝트 하나의 상세 정보(인원수 포함) 조회. 없으면 404
    @Transactional(readOnly = true)
    public ProjectDetailResult getProjectDetail(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        long memberCount = projectMemberRepository.countByProjectId(projectId);

        return new ProjectDetailResult(
                project.getId(),
                project.getProjectName(),
                project.getDescription(),
                imageUrl(project),
                memberCount,
                project.getCreatedBy(),
                project.getCreatedAt()
        );
    }

    // 주소 만들기는 문자열 조립이라 저장소에 닿지 않는다. 그래서 파일이 실제로 있는지는
    // 확인하지 않는다 — 키가 있으면 주소를 준다.
    private String imageUrl(Project project) {
        if (project.getImageKey() == null) {
            return null;
        }
        return fileStorage.publicUrl(project.getImageKey()).toString();
    }
}
