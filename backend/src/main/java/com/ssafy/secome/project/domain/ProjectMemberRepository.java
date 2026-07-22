package com.ssafy.secome.project.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

    boolean existsByProjectIdAndMemberId(Long projectId, Long memberId);

    // 내가 속한 프로젝트 멤버십 전체 조회
    List<ProjectMember> findByMemberId(Long memberId);

    // 프로젝트 상세 조회의 memberCount 용
    long countByProjectId(Long projectId);
}
