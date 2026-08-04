package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.ai.application.DocumentDrafter;
import com.ssafy.secome.ai.application.InterviewQa;
import com.ssafy.secome.ai.application.ProjectBrief;
import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.ai.application.TemplateSuggestion;
import com.ssafy.secome.project.application.InterviewAnswerResult;
import com.ssafy.secome.project.application.ProjectDetailResult;
import com.ssafy.secome.project.application.ProjectInterviewQueryService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.application.ProjectQueryService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentDraftServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEMBER_ID = 10L;

    @Mock
    private ProjectQueryService projectQueryService;

    @Mock
    private ProjectInterviewQueryService projectInterviewQueryService;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @Mock
    private DocumentDrafter documentDrafter;

    @InjectMocks
    private DocumentDraftService documentDraftService;

    private void 프로젝트가_있고_멤버다(String description) {
        given(projectQueryService.getProjectDetail(PROJECT_ID)).willReturn(
                new ProjectDetailResult(PROJECT_ID, "세컴 회의 비서", description, null, 3L, MEMBER_ID, Instant.now()));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
    }

    private ProjectBrief 보낸_페이로드() {
        ArgumentCaptor<ProjectBrief> captor = ArgumentCaptor.forClass(ProjectBrief.class);
        verify(documentDrafter).recommendTemplates(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("프로젝트 이름·설명과 인터뷰 문답을 실어 추천을 받아 그대로 돌려준다")
    void 추천_정상() {
        프로젝트가_있고_멤버다("회의 음성을 STT로 받는 협업 툴");
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of(
                new InterviewAnswerResult("팀 규모는?", "6명"),
                new InterviewAnswerResult("걱정되는 부분은?", "STT 정확도")));
        given(documentDrafter.recommendTemplates(any())).willReturn(new TemplateRecommendation(
                List.of(new TemplateSuggestion("요구사항 명세서", "STT 요구정의.")), List.of()));

        TemplateRecommendation recommendation = documentDraftService.recommendTemplates(PROJECT_ID, MEMBER_ID);

        ProjectBrief brief = 보낸_페이로드();
        assertThat(brief.projectName()).isEqualTo("세컴 회의 비서");
        assertThat(brief.projectDescription()).isEqualTo("회의 음성을 STT로 받는 협업 툴");
        assertThat(brief.interviewAnswers())
                .extracting(InterviewQa::question, InterviewQa::answer)
                .containsExactly(tuple("팀 규모는?", "6명"), tuple("걱정되는 부분은?", "STT 정확도"));
        assertThat(recommendation.recommended())
                .containsExactly(new TemplateSuggestion("요구사항 명세서", "STT 요구정의."));
    }

    @Test
    @DisplayName("인터뷰를 건너뛴 프로젝트도 이름·설명만으로 추천을 받는다")
    void 인터뷰_없음() {
        프로젝트가_있고_멤버다("설명");
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of());
        given(documentDrafter.recommendTemplates(any()))
                .willReturn(new TemplateRecommendation(List.of(), List.of()));

        documentDraftService.recommendTemplates(PROJECT_ID, MEMBER_ID);

        assertThat(보낸_페이로드().interviewAnswers()).isEmpty();
    }

    @Test
    @DisplayName("답을 건너뛴 문항과 질문 문구가 없는 옛 행은 페이로드에서 뺀다")
    void 답변_필터링() {
        프로젝트가_있고_멤버다("설명");
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of(
                new InterviewAnswerResult("답한 질문", "답변"),
                new InterviewAnswerResult("답을 건너뛴 질문", null),
                new InterviewAnswerResult("공백만 답한 질문", "   "),
                new InterviewAnswerResult(null, "컬럼 추가 전 행")));
        given(documentDrafter.recommendTemplates(any()))
                .willReturn(new TemplateRecommendation(List.of(), List.of()));

        documentDraftService.recommendTemplates(PROJECT_ID, MEMBER_ID);

        assertThat(보낸_페이로드().interviewAnswers())
                .extracting(InterviewQa::question)
                .containsExactly("답한 질문");
    }

    @Test
    @DisplayName("답변은 1,000자, 프로젝트 설명은 2,000자로 잘라 보낸다")
    void 길이_절단() {
        프로젝트가_있고_멤버다("설".repeat(2001));
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of(
                new InterviewAnswerResult("질문", "답".repeat(1001))));
        given(documentDrafter.recommendTemplates(any()))
                .willReturn(new TemplateRecommendation(List.of(), List.of()));

        documentDraftService.recommendTemplates(PROJECT_ID, MEMBER_ID);

        ProjectBrief brief = 보낸_페이로드();
        assertThat(brief.projectDescription()).hasSize(2000);
        assertThat(brief.interviewAnswers().getFirst().answer()).hasSize(1000);
    }

    @Test
    @DisplayName("설명 없는 프로젝트는 빈 문자열로 보낸다")
    void 설명_없음() {
        프로젝트가_있고_멤버다(null);
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of());
        given(documentDrafter.recommendTemplates(any()))
                .willReturn(new TemplateRecommendation(List.of(), List.of()));

        documentDraftService.recommendTemplates(PROJECT_ID, MEMBER_ID);

        assertThat(보낸_페이로드().projectDescription()).isEmpty();
    }

    @Test
    @DisplayName("없는 프로젝트면 멤버십을 보기 전에 404 로 끝낸다")
    void 프로젝트_없음() {
        given(projectQueryService.getProjectDetail(PROJECT_ID))
                .willThrow(new ProjectNotFoundException(PROJECT_ID));

        assertThatThrownBy(() -> documentDraftService.recommendTemplates(PROJECT_ID, MEMBER_ID))
                .isInstanceOf(ProjectNotFoundException.class);

        verify(documentDrafter, never()).recommendTemplates(any());
    }

    @Test
    @DisplayName("멤버가 아니면 AI 를 부르지 않고 403 으로 끝낸다")
    void 멤버_아님() {
        given(projectQueryService.getProjectDetail(PROJECT_ID)).willReturn(
                new ProjectDetailResult(PROJECT_ID, "세컴 회의 비서", "설명", null, 3L, 99L, Instant.now()));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(false);

        assertThatThrownBy(() -> documentDraftService.recommendTemplates(PROJECT_ID, MEMBER_ID))
                .isInstanceOf(NotProjectMemberException.class);

        verify(documentDrafter, never()).recommendTemplates(any());
    }
}
