package com.ssafy.secome.project.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectInterviewAnswerRepository extends JpaRepository<ProjectInterviewAnswer, Long> {

    // 프로젝트 삭제 시 인터뷰 답변을 함께 정리하기 위함
    void deleteAllByProjectId(Long projectId);

    // AI 페이로드는 인터뷰를 진행한 순서 그대로 실어야 문답의 맥락이 유지된다.
    List<ProjectInterviewAnswer> findByProjectIdOrderBySortOrderAsc(Long projectId);
}
