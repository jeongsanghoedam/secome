package com.ssafy.secome.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class ProjectInterviewAnswerRepositoryTest {

    @Autowired
    private ProjectInterviewAnswerRepository projectInterviewAnswerRepository;

    @Test
    @DisplayName("해당 프로젝트의 답변만 삭제하고 다른 프로젝트 답변은 남긴다")
    void 프로젝트_답변_일괄_삭제() {
        projectInterviewAnswerRepository.saveAndFlush(
                ProjectInterviewAnswer.create(1L, "왜 이 프로젝트를 시작했나요?", "이유", 0));
        projectInterviewAnswerRepository.saveAndFlush(
                ProjectInterviewAnswer.create(2L, "왜 이 프로젝트를 시작했나요?", "다른 프로젝트", 0)); // 삭제 대상 아님

        projectInterviewAnswerRepository.deleteAllByProjectId(1L);

        assertThat(projectInterviewAnswerRepository.findAll())
                .extracting(ProjectInterviewAnswer::getProjectId)
                .containsExactly(2L);
    }

    @Test
    @DisplayName("답변이 없는 프로젝트를 대상으로 해도 예외 없이 지나간다")
    void 답변_없음() {
        projectInterviewAnswerRepository.deleteAllByProjectId(999L);
    }

    @Test
    @DisplayName("해당 프로젝트의 답변만 sort_order 오름차순으로 준다")
    void 프로젝트_답변_순서대로_조회() {
        // 저장 순서를 일부러 뒤집어 둔다 — id 순으로 나오면 통과하지 못하게
        projectInterviewAnswerRepository.saveAndFlush(
                ProjectInterviewAnswer.create(1L, "두 번째 질문", "두 번째", 1));
        projectInterviewAnswerRepository.saveAndFlush(
                ProjectInterviewAnswer.create(1L, "첫 번째 질문", "첫 번째", 0));
        projectInterviewAnswerRepository.saveAndFlush(
                ProjectInterviewAnswer.create(2L, "다른 프로젝트 질문", "다른 프로젝트", 0));

        assertThat(projectInterviewAnswerRepository.findByProjectIdOrderBySortOrderAsc(1L))
                .extracting(ProjectInterviewAnswer::getQuestionText, ProjectInterviewAnswer::getAnswerText)
                .containsExactly(
                        tuple("첫 번째 질문", "첫 번째"),
                        tuple("두 번째 질문", "두 번째"));
    }

    @Test
    @DisplayName("답변이 없는 프로젝트는 빈 목록을 준다")
    void 답변_없는_프로젝트_조회() {
        assertThat(projectInterviewAnswerRepository.findByProjectIdOrderBySortOrderAsc(999L)).isEmpty();
    }
}
