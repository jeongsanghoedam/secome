package com.ssafy.secome.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProjectBriefAssemblerTest {

    @Test
    @DisplayName("이름·설명과 문답을 그대로 실어 준다")
    void 정상() {
        ProjectBrief brief = ProjectBriefAssembler.assemble(
                "세컴 회의 비서", "회의 음성을 STT로 받는 협업 툴",
                List.of(new InterviewQa("팀 규모는?", "6명"),
                        new InterviewQa("걱정되는 부분은?", "STT 정확도")));

        assertThat(brief.projectName()).isEqualTo("세컴 회의 비서");
        assertThat(brief.projectDescription()).isEqualTo("회의 음성을 STT로 받는 협업 툴");
        // 순서는 부르는 쪽이 맞춰 놓은 그대로 — 인터뷰 진행 순서가 문답의 맥락이다
        assertThat(brief.interviewAnswers())
                .extracting(InterviewQa::question, InterviewQa::answer)
                .containsExactly(tuple("팀 규모는?", "6명"), tuple("걱정되는 부분은?", "STT 정확도"));
    }

    @Test
    @DisplayName("인터뷰를 건너뛴 프로젝트는 빈 문답으로 나간다")
    void 문답_없음() {
        ProjectBrief brief = ProjectBriefAssembler.assemble("세컴 회의 비서", "설명", List.of());

        assertThat(brief.interviewAnswers()).isEmpty();
    }

    @Test
    @DisplayName("질문 문구가 없는 옛 행만 뺀다")
    void 필터링() {
        ProjectBrief brief = ProjectBriefAssembler.assemble("세컴 회의 비서", "설명",
                List.of(new InterviewQa("답한 질문", "답변"),
                        new InterviewQa("답을 건너뛴 질문", null),
                        // 컬럼 추가 전 개발 데이터. 빈 question 은 AI 스키마 위반이라
                        // 그대로 보내면 요청 전체가 422 로 거절된다
                        new InterviewQa(null, "질문 문구가 없는 행")));

        assertThat(brief.interviewAnswers())
                .extracting(InterviewQa::question)
                .containsExactly("답한 질문", "답을 건너뛴 질문");
    }

    @Test
    @DisplayName("건너뛴 문항도 빈 답변으로 싣는다 - 빼면 AI 가 같은 질문을 다시 추천한다")
    void 건너뛴_문항_포함() {
        ProjectBrief brief = ProjectBriefAssembler.assemble("세컴 회의 비서", "설명",
                List.of(new InterviewQa("null 로 건너뜀", null),
                        new InterviewQa("공백으로 건너뜀", "   ")));

        assertThat(brief.interviewAnswers())
                .extracting(InterviewQa::question, InterviewQa::answer)
                // null 은 ""  로 정규화한다 — AI 스키마가 answer: str 라 null 을 422 로 거절한다.
                // 공백은 그대로 둬도 프롬프트가 strip() 으로 같게 읽는다.
                .containsExactly(tuple("null 로 건너뜀", ""), tuple("공백으로 건너뜀", "   "));
    }

    @Test
    @DisplayName("답변은 1,000자, 프로젝트 설명은 2,000자로 자른다")
    void 절단() {
        ProjectBrief brief = ProjectBriefAssembler.assemble(
                "세컴 회의 비서", "설".repeat(2001),
                List.of(new InterviewQa("질문", "답".repeat(1001))));

        assertThat(brief.projectDescription()).hasSize(2000);
        assertThat(brief.interviewAnswers().getFirst().answer()).hasSize(1000);
    }

    @Test
    @DisplayName("상한과 정확히 같은 길이는 자르지 않는다")
    void 절단_경계() {
        ProjectBrief brief = ProjectBriefAssembler.assemble(
                "세컴 회의 비서", "설".repeat(2000),
                List.of(new InterviewQa("질문", "답".repeat(1000))));

        assertThat(brief.projectDescription()).hasSize(2000);
        assertThat(brief.interviewAnswers().getFirst().answer()).hasSize(1000);
    }

    @Test
    @DisplayName("설명 없는 프로젝트는 빈 문자열로 보낸다 - AI 서버의 기본값과 같다")
    void 설명_없음() {
        assertThat(ProjectBriefAssembler.assemble("세컴 회의 비서", null, List.of())
                .projectDescription()).isEmpty();
    }
}
