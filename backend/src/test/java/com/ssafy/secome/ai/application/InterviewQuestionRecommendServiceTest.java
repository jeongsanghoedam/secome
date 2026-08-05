package com.ssafy.secome.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.project.application.InterviewAnswerResult;
import com.ssafy.secome.project.application.ProjectDetailResult;
import com.ssafy.secome.project.application.ProjectInterviewQueryService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.application.ProjectQueryService;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InterviewQuestionRecommendServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEMBER_ID = 10L;
    private static final int MAX_COUNT = 30;

    @Mock
    private ProjectQueryService projectQueryService;

    @Mock
    private ProjectInterviewQueryService projectInterviewQueryService;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @Mock
    private InterviewAdvisor interviewAdvisor;

    @InjectMocks
    private InterviewQuestionRecommendService interviewQuestionRecommendService;

    private void 프로젝트가_있고_멤버다() {
        given(projectQueryService.getProjectDetail(PROJECT_ID)).willReturn(new ProjectDetailResult(
                PROJECT_ID, "세컴 회의 비서", "회의 음성을 STT로 받는 협업 툴", null, 3L, MEMBER_ID, Instant.now()));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
    }

    private void 기존_문답이(List<InterviewAnswerResult> answers) {
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(answers);
    }

    private static List<InterviewAnswerResult> 답변_행(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> new InterviewAnswerResult("Q" + i, "A" + i))
                .toList();
    }

    private void AI_가_추천한_질문(String... questions) {
        given(interviewAdvisor.recommendQuestions(any())).willReturn(List.of(questions));
    }

    private InterviewQuestionRecommendation 추천() {
        return interviewQuestionRecommendService.recommendQuestions(PROJECT_ID, MEMBER_ID);
    }

    @Test
    @DisplayName("문답을 실어 추천을 받고 누적 개수·상한을 함께 돌려준다")
    void 정상() {
        프로젝트가_있고_멤버다();
        기존_문답이(List.of(new InterviewAnswerResult("팀 규모는?", "6명")));
        AI_가_추천한_질문("타깃 사용자는?", "예산은?");

        InterviewQuestionRecommendation recommendation = 추천();

        assertThat(recommendation.questions()).containsExactly("타깃 사용자는?", "예산은?");
        assertThat(recommendation.totalCount()).isEqualTo(1);
        assertThat(recommendation.maxCount()).isEqualTo(MAX_COUNT);

        ArgumentCaptor<ProjectBrief> captor = ArgumentCaptor.forClass(ProjectBrief.class);
        verify(interviewAdvisor).recommendQuestions(captor.capture());
        assertThat(captor.getValue().projectName()).isEqualTo("세컴 회의 비서");
        assertThat(captor.getValue().interviewAnswers())
                .extracting(InterviewQa::question).containsExactly("팀 규모는?");
    }

    @Test
    @DisplayName("인터뷰를 아직 안 한 프로젝트도 이름·설명만으로 추천을 받는다")
    void 문답_없음() {
        프로젝트가_있고_멤버다();
        기존_문답이(List.of());
        AI_가_추천한_질문("무엇을 만드나요?");

        InterviewQuestionRecommendation recommendation = 추천();

        assertThat(recommendation.questions()).containsExactly("무엇을 만드나요?");
        assertThat(recommendation.totalCount()).isZero();
    }

    @Test
    @DisplayName("남은 슬롯보다 많이 오면 잘라 낸다 - 넘게 노출하면 정상 제출이 409 로 끝난다")
    void 남은_슬롯_절단() {
        프로젝트가_있고_멤버다();
        기존_문답이(답변_행(28));
        AI_가_추천한_질문("Q1", "Q2", "Q3", "Q4", "Q5");

        InterviewQuestionRecommendation recommendation = 추천();

        assertThat(recommendation.questions()).containsExactly("Q1", "Q2");
        assertThat(recommendation.totalCount()).isEqualTo(28);
    }

    @Test
    @DisplayName("슬롯이 하나 남으면 하나만 노출한다")
    void 남은_슬롯_하나() {
        프로젝트가_있고_멤버다();
        기존_문답이(답변_행(29));
        AI_가_추천한_질문("Q1", "Q2", "Q3");

        assertThat(추천().questions()).containsExactly("Q1");
    }

    @Test
    @DisplayName("가득 차면 AI 를 부르지 않고 빈 목록으로 끝낸다")
    void 가득참() {
        프로젝트가_있고_멤버다();
        기존_문답이(답변_행(30));

        InterviewQuestionRecommendation recommendation = 추천();

        // 답을 저장할 수 없는 질문을 만드는 과금·대기는 낭비다
        assertThat(recommendation.questions()).isEmpty();
        assertThat(recommendation.totalCount()).isEqualTo(30);
        verify(interviewAdvisor, never()).recommendQuestions(any());
    }

    @Test
    @DisplayName("질문 문구 없는 레거시 행도 누적 개수에 센다 - Assembler 적용 전 원본 행 수 기준")
    void 레거시_행_포함_카운트() {
        프로젝트가_있고_멤버다();
        // 25행은 정상, 5행은 컬럼 추가 전 레거시. Assembler 는 뒤 5행을 빼지만 슬롯은 차지한다
        기존_문답이(java.util.stream.Stream.concat(
                답변_행(25).stream(),
                IntStream.range(0, 5).mapToObj(i -> new InterviewAnswerResult(null, "레거시" + i))
        ).toList());

        InterviewQuestionRecommendation recommendation = 추천();

        assertThat(recommendation.totalCount()).isEqualTo(30);
        assertThat(recommendation.questions()).isEmpty();
        verify(interviewAdvisor, never()).recommendQuestions(any());
    }

    @Test
    @DisplayName("빈 추천은 정상이다 - 더 물을 것 없음")
    void 빈_추천() {
        프로젝트가_있고_멤버다();
        기존_문답이(List.of());
        AI_가_추천한_질문();

        assertThat(추천().questions()).isEmpty();
    }

    @Test
    @DisplayName("없는 프로젝트면 멤버십을 보기 전에 404 로 끝낸다")
    void 프로젝트_없음() {
        given(projectQueryService.getProjectDetail(PROJECT_ID))
                .willThrow(new ProjectNotFoundException(PROJECT_ID));

        assertThatThrownBy(this::추천).isInstanceOf(ProjectNotFoundException.class);

        verify(interviewAdvisor, never()).recommendQuestions(any());
    }

    @Test
    @DisplayName("멤버가 아니면 AI 를 부르지 않고 403 으로 끝낸다")
    void 멤버_아님() {
        given(projectQueryService.getProjectDetail(PROJECT_ID)).willReturn(new ProjectDetailResult(
                PROJECT_ID, "세컴 회의 비서", "설명", null, 3L, 99L, Instant.now()));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(false);

        assertThatThrownBy(this::추천).isInstanceOf(NotProjectMemberException.class);

        verify(interviewAdvisor, never()).recommendQuestions(any());
    }
}
