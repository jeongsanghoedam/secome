package com.ssafy.secome.project.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectInterviewAnswerRepository extends JpaRepository<ProjectInterviewAnswer, Long> {

    // 프로젝트 삭제 시 인터뷰 답변을 함께 정리하기 위함
    void deleteAllByProjectId(Long projectId);
}
