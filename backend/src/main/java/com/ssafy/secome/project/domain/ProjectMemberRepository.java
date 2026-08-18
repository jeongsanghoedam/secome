package com.ssafy.secome.project.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

    boolean existsByProjectIdAndMemberId(Long projectId, Long memberId);

    // 다른 도메인이 "이 사람이 리더인가"를 물을 때 (문서 삭제 권한 등)
    boolean existsByProjectIdAndMemberIdAndRole(Long projectId, Long memberId, ProjectRole role);

    // 내가 속한 프로젝트 멤버십 전체 조회
    List<ProjectMember> findByMemberId(Long memberId);

    // 프로젝트 상세 조회의 memberCount 용
    long countByProjectId(Long projectId);

    // 멤버 목록 조회. 리더가 프로젝트 생성 시 먼저 합류하므로 가입순이면 리더가 맨 앞에 온다
    List<ProjectMember> findByProjectIdOrderByJoinedAtAsc(Long projectId);

    // 요청자가 이 프로젝트에서 어떤 역할인지 확인용 (멤버 추가 권한 검증)
    Optional<ProjectMember> findByProjectIdAndMemberId(Long projectId, Long memberId);

    // 프로젝트 삭제 시 멤버십을 함께 정리하기 위함
    void deleteAllByProjectId(Long projectId);

    // 알림 발송 대상. memberId 만 읽어 ProjectMember 행 전체를 끌어오지 않는다.
    @Query("SELECT pm.memberId FROM ProjectMember pm WHERE pm.projectId = :projectId")
    List<Long> findMemberIdsByProjectId(@Param("projectId") Long projectId);
}
