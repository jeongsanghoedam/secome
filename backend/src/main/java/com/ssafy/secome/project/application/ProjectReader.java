package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 다른 도메인(timeline)이 프로젝트의 존재만 확인하는 경계.
 *
 * <p>존재 여부는 멤버십과 다른 질문이라 {@link ProjectMembershipReader} 에 얹지 않았다 —
 * 없는 프로젝트는 404, 있지만 남의 프로젝트는 403 으로 갈린다.
 */
@Component
@RequiredArgsConstructor
public class ProjectReader {

    private final ProjectRepository projectRepository;

    public boolean exists(Long projectId) {
        return projectRepository.existsById(projectId);
    }
}
