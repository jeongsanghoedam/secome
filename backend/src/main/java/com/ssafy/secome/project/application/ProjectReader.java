package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.List;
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

    /**
     * 모든 프로젝트의 ID. 주간 배치가 돌 대상을 집는다.
     *
     * <p>페이지를 나누지 않는다 — 프로젝트 하나당 AI 호출이 20초~2분이라, 목록을 읽는 비용이
     * 아니라 <b>도는 시간</b>이 이 배치의 한계다. 그게 문제가 될 규모면 목록을 자르는 게 아니라
     * "최근 활동이 있는 프로젝트만" 으로 조건을 좁혀야 한다.
     */
    public List<Long> allIds() {
        return projectRepository.findAllIds();
    }
}
