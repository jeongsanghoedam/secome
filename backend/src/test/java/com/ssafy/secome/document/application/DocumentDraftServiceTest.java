package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.ai.application.DocumentDrafter;
import com.ssafy.secome.ai.application.DraftSpec;
import com.ssafy.secome.ai.application.GeneratedDraft;
import com.ssafy.secome.ai.application.InterviewQa;
import com.ssafy.secome.ai.application.ProjectBrief;
import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.ai.application.TemplateSuggestion;
import com.ssafy.secome.document.domain.DocumentCategory;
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

    @Mock
    private DocumentContentRenderer documentContentRenderer;

    @Mock
    private DocumentService documentService;

    @InjectMocks
    private DocumentDraftService documentDraftService;

    private void 프로젝트가_있고_멤버다(String description) {
        given(projectQueryService.getProjectDetail(PROJECT_ID)).willReturn(
                new ProjectDetailResult(PROJECT_ID, "세컴 회의 비서", description, 3L, MEMBER_ID, Instant.now()));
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
                new ProjectDetailResult(PROJECT_ID, "세컴 회의 비서", "설명", 3L, 99L, Instant.now()));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(false);

        assertThatThrownBy(() -> documentDraftService.recommendTemplates(PROJECT_ID, MEMBER_ID))
                .isInstanceOf(NotProjectMemberException.class);

        verify(documentDrafter, never()).recommendTemplates(any());
    }

    private static final DraftSpec SPEC = new DraftSpec("프로젝트기획서", "MVP 범위 정리.", List.of("API 명세서"));

    // 변환기는 포트라 mock 이다. 첫 H1 제거 같은 변환 규칙은 구현체 테스트가 따로 검증하고,
    // 여기서는 "변환한 값을 그대로 저장하는가"만 본다.
    private void AI_가_돌려준_초안(String title, String markdown, String html) {
        given(documentDrafter.generateDraft(any(), any())).willReturn(new GeneratedDraft(title, markdown));
        given(documentContentRenderer.toHtml(markdown)).willReturn(html);
    }

    private DocumentCreateCommand 저장된_커맨드() {
        ArgumentCaptor<DocumentCreateCommand> captor = ArgumentCaptor.forClass(DocumentCreateCommand.class);
        verify(documentService).createDocument(eq(PROJECT_ID), eq(MEMBER_ID), captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("초안을 HTML 로 옮기고 응답 제목으로 카테고리를 정해 저장한다")
    void 초안_정상_저장() {
        프로젝트가_있고_멤버다("설명");
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of());
        // 요청은 "프로젝트기획서" 였지만 AI 가 표준 표기로 고쳐 준다
        AI_가_돌려준_초안("프로젝트 기획서", "# 프로젝트 기획서\n\n## 배경\n문제 정의.",
                "<h2>배경</h2>\n<p>문제 정의.</p>");

        documentDraftService.createDraft(PROJECT_ID, MEMBER_ID, SPEC);

        DocumentCreateCommand command = 저장된_커맨드();
        assertThat(command.title()).isEqualTo("프로젝트 기획서");
        assertThat(command.category()).isEqualTo(DocumentCategory.PLANNING);
        assertThat(command.folderId()).isNull();   // 초안은 루트에 만들어진다
        assertThat(command.content()).isEqualTo("<h2>배경</h2>\n<p>문제 정의.</p>");
    }

    @Test
    @DisplayName("모르는 제목은 OTHER 로 저장한다 - 사용자가 직접 적은 제목이 여기로 온다")
    void 초안_미지_제목() {
        프로젝트가_있고_멤버다("설명");
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of());
        AI_가_돌려준_초안("우리 팀 온보딩 문서", "# 우리 팀 온보딩 문서\n\n내용.", "<p>내용.</p>");

        documentDraftService.createDraft(PROJECT_ID, MEMBER_ID, SPEC);

        assertThat(저장된_커맨드().category()).isEqualTo(DocumentCategory.OTHER);
    }

    @Test
    @DisplayName("AI 페이로드는 추천과 같은 규칙으로 만든다")
    void 초안_페이로드_공유() {
        프로젝트가_있고_멤버다("설명");
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of(
                new InterviewAnswerResult("답한 질문", "답변"),
                new InterviewAnswerResult(null, "컬럼 추가 전 행")));
        AI_가_돌려준_초안("프로젝트 기획서", "# 제목\n\n내용.", "<p>내용.</p>");

        documentDraftService.createDraft(PROJECT_ID, MEMBER_ID, SPEC);

        ArgumentCaptor<ProjectBrief> captor = ArgumentCaptor.forClass(ProjectBrief.class);
        verify(documentDrafter).generateDraft(captor.capture(), any());
        assertThat(captor.getValue().interviewAnswers())
                .extracting(InterviewQa::question)
                .containsExactly("답한 질문");
    }

    @Test
    @DisplayName("제목 한 줄뿐이라 변환 결과가 비면 저장하지 않고 500 으로 끝낸다")
    void 초안_변환_결과_빈_본문() {
        프로젝트가_있고_멤버다("설명");
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of());
        // 호출 경계의 "빈 content" 검증은 통과한다 - 변환해 봐야 알 수 있는 경우다
        AI_가_돌려준_초안("프로젝트 기획서", "# 프로젝트 기획서", "");

        assertThatThrownBy(() -> documentDraftService.createDraft(PROJECT_ID, MEMBER_ID, SPEC))
                .isInstanceOf(EmptyDraftContentException.class);

        verify(documentService, never()).createDocument(any(), any(), any());
    }

    @Test
    @DisplayName("AI 호출이 실패하면 저장하지 않는다")
    void 초안_AI_실패() {
        프로젝트가_있고_멤버다("설명");
        given(projectInterviewQueryService.findAnswers(PROJECT_ID)).willReturn(List.of());
        given(documentDrafter.generateDraft(any(), any())).willThrow(new IllegalStateException("AI 실패"));

        assertThatThrownBy(() -> documentDraftService.createDraft(PROJECT_ID, MEMBER_ID, SPEC))
                .isInstanceOf(IllegalStateException.class);

        verify(documentService, never()).createDocument(any(), any(), any());
    }

    @Test
    @DisplayName("멤버가 아니면 초안도 AI 를 부르지 않고 403 으로 끝낸다")
    void 초안_멤버_아님() {
        given(projectQueryService.getProjectDetail(PROJECT_ID)).willReturn(
                new ProjectDetailResult(PROJECT_ID, "세컴 회의 비서", "설명", 3L, 99L, Instant.now()));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(false);

        assertThatThrownBy(() -> documentDraftService.createDraft(PROJECT_ID, MEMBER_ID, SPEC))
                .isInstanceOf(NotProjectMemberException.class);

        verify(documentDrafter, never()).generateDraft(any(), any());
        verify(documentService, never()).createDocument(any(), any(), any());
    }
}
