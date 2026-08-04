package com.ssafy.secome.ai.application;

import com.ssafy.secome.project.application.InterviewAnswerResult;
import com.ssafy.secome.project.application.ProjectDetailResult;
import com.ssafy.secome.project.application.ProjectInterviewPolicy;
import com.ssafy.secome.project.application.ProjectInterviewQueryService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectQueryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 지금까지의 문답을 근거로 무엇을 더 물으면 좋을지 받아온다.
 *
 * <p><b>project 가 아니라 ai 에 두는 것은 순환을 피하기 위해서다.</b> 챗봇
 * ({@link ProjectAssistantService})이 이미 ai → project 방향을 쓰고 있어서, project 가 ai 를
 * import 하는 순간 도메인 순환이 된다(AGENTS.md 규칙 3). 배치가 취향이 아니라 규칙의 강제다.
 * 답변 추가는 AI 를 부르지 않으므로 project 에 남는다.
 *
 * <p><b>트랜잭션을 걸지 않는다.</b> 검증·조회 뒤가 바깥 호출이라 한 트랜잭션으로 묶으면 답을
 * 기다리는 동안 DB 커넥션을 쥐고 있게 된다 — 챗봇과 같은 이유다.
 */
@Service
@RequiredArgsConstructor
public class InterviewQuestionRecommendService {

    private final ProjectQueryService projectQueryService;
    private final ProjectInterviewQueryService projectInterviewQueryService;
    private final ProjectMembershipReader projectMembershipReader;
    private final InterviewAdvisor interviewAdvisor;

    /**
     * 검증은 존재(404) → 멤버십(403) 순이다. <b>멤버면 충분</b>하다 — 저장하는 것이 없는 조회
     * 성격이라, 프로젝트 정의를 바꾸는 답변 추가(리더 전용)와 권한이 다른 게 의도다.
     */
    public InterviewQuestionRecommendation recommendQuestions(Long projectId, Long memberId) {
        ProjectDetailResult project = projectQueryService.getProjectDetail(projectId);
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }

        List<InterviewAnswerResult> answers = projectInterviewQueryService.findAnswers(projectId);
        // 세는 값은 Assembler 를 거치기 전 원본 행 수다 — Assembler 는 질문 문구가 없는 레거시
        // 행을 빼므로, 걸러진 목록으로 세면 남은 슬롯을 실제보다 넉넉하게 계산한다.
        int totalCount = answers.size();
        int remainingSlots = ProjectInterviewPolicy.MAX_ANSWER_COUNT - totalCount;

        // 가득 찼으면 AI 를 부르지 않는다 — 답을 저장할 수 없는 질문을 만드는 과금·대기는 낭비다.
        if (remainingSlots <= 0) {
            return new InterviewQuestionRecommendation(
                    List.of(), totalCount, ProjectInterviewPolicy.MAX_ANSWER_COUNT);
        }

        ProjectBrief brief = ProjectBriefAssembler.assemble(
                project.projectName(),
                project.description(),
                answers.stream()
                        .map(answer -> new InterviewQa(answer.questionText(), answer.answerText()))
                        .toList());

        return new InterviewQuestionRecommendation(
                trimToRemainingSlots(interviewAdvisor.recommendQuestions(brief), remainingSlots),
                totalCount,
                ProjectInterviewPolicy.MAX_ANSWER_COUNT);
    }

    /**
     * 남은 슬롯보다 많이 노출하지 않는다. 노출된 질문은 답이 없어도 전부 저장되므로, 슬롯을
     * 넘겨 보여주면 <b>마지막 라운드의 정상 제출이 409 로 끝난다</b>(29행 상태에서 5개를 보여준 뒤
     * 34행을 시도하는 꼴). "5개 보여주고 골라 답한다"는 답한 것만 저장하던 때의 계약이다.
     */
    private static List<String> trimToRemainingSlots(List<String> questions, int remainingSlots) {
        return questions.size() <= remainingSlots ? questions : questions.subList(0, remainingSlots);
    }
}
