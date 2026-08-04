package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.project.domain.ProjectInterviewAnswer;
import com.ssafy.secome.project.domain.ProjectInterviewAnswerRepository;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectInterviewQueryServiceTest {

    @Mock
    private ProjectInterviewAnswerRepository projectInterviewAnswerRepository;

    @InjectMocks
    private ProjectInterviewQueryService projectInterviewQueryService;

    @Test
    @DisplayName("질문 원문과 답변을 리포지토리가 준 순서 그대로 반환한다")
    void 문답_조회() {
        given(projectInterviewAnswerRepository.findByProjectIdOrderBySortOrderAsc(1L))
                .willReturn(List.of(
                        ProjectInterviewAnswer.create(1L, "첫 번째 질문", "첫 번째 답변", 0),
                        ProjectInterviewAnswer.create(1L, "두 번째 질문", "두 번째 답변", 1)));

        assertThat(projectInterviewQueryService.findAnswers(1L))
                .extracting(InterviewAnswerResult::questionText, InterviewAnswerResult::answerText)
                .containsExactly(
                        tuple("첫 번째 질문", "첫 번째 답변"),
                        tuple("두 번째 질문", "두 번째 답변"));
    }

    @Test
    @DisplayName("빈 답변이나 문구 없는 옛 행도 거르지 않고 그대로 준다")
    void 거르지_않음() {
        given(projectInterviewAnswerRepository.findByProjectIdOrderBySortOrderAsc(1L))
                .willReturn(List.of(
                        ProjectInterviewAnswer.create(1L, null, "컬럼 추가 전 행", 0),
                        ProjectInterviewAnswer.create(1L, "답을 건너뛴 질문", "  ", 1)));

        assertThat(projectInterviewQueryService.findAnswers(1L))
                .extracting(InterviewAnswerResult::questionText, InterviewAnswerResult::answerText)
                .containsExactly(
                        tuple(null, "컬럼 추가 전 행"),
                        tuple("답을 건너뛴 질문", "  "));
    }

    @Test
    @DisplayName("인터뷰를 건너뛴 프로젝트는 빈 목록을 준다")
    void 인터뷰_없음() {
        given(projectInterviewAnswerRepository.findByProjectIdOrderBySortOrderAsc(1L)).willReturn(List.of());

        assertThat(projectInterviewQueryService.findAnswers(1L)).isEmpty();
    }
}
