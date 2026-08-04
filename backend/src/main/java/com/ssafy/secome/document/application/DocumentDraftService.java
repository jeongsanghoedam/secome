package com.ssafy.secome.document.application;

import com.ssafy.secome.ai.application.DocumentDrafter;
import com.ssafy.secome.ai.application.InterviewQa;
import com.ssafy.secome.ai.application.ProjectBrief;
import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.project.application.InterviewAnswerResult;
import com.ssafy.secome.project.application.ProjectDetailResult;
import com.ssafy.secome.project.application.ProjectInterviewQueryService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectQueryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 프로젝트를 근거로 AI 에게 서류를 맡기는 유스케이스.
 *
 * <p><b>클래스에 {@code @Transactional} 을 걸지 않는다.</b> AI 호출이 수십 초짜리(추천 실측
 * 36~62초)라 그 시간만큼 커넥션을 물고 있게 된다. 필요한 읽기는 각 조회 서비스가 자기 트랜잭션
 * 안에서 끝내고, 저장이 생기면 저장 구간에만 건다.
 */
@Service
@RequiredArgsConstructor
public class DocumentDraftService {

    // 우리가 보내는 길이의 안전판. AI 와 협의한 값이 아니라 백엔드가 정한 상한이다.
    // 답변은 저장 시점(@Size)에도 같은 수로 막지만, 그 검증이 생기기 전에 저장된 행이 있다.
    private static final int MAX_ANSWER_LENGTH = 1_000;
    private static final int MAX_PROJECT_DESCRIPTION_LENGTH = 2_000;

    private final ProjectQueryService projectQueryService;
    private final ProjectInterviewQueryService projectInterviewQueryService;
    private final ProjectMembershipReader projectMembershipReader;
    private final DocumentDrafter documentDrafter;

    /**
     * 만들면 좋을 서류를 추천받는다. 저장하는 것이 없어 실패해도 되돌릴 것이 없다.
     *
     * <p>추천이 비어 있어도 정상이다 — 부르는 쪽은 "추천 없음"으로 다룬다.
     */
    public TemplateRecommendation recommendTemplates(Long projectId, Long memberId) {
        return documentDrafter.recommendTemplates(buildBrief(projectId, memberId));
    }

    /**
     * 추천과 초안이 같은 근거를 쓰도록 페이로드 구성을 여기 한 곳에 모은다. 두 군데로 갈라지면
     * 답변 필터링 규칙이 서로 어긋난다.
     *
     * <p>검증은 존재(404) → 멤버십(403) 순이다. 남의 프로젝트인지 알려주기 전에 있는지부터
     * 답하는 기존 문서 API 와 순서를 맞춘다.
     */
    private ProjectBrief buildBrief(Long projectId, Long memberId) {
        ProjectDetailResult project = projectQueryService.getProjectDetail(projectId);
        validateProjectMember(projectId, memberId);

        return new ProjectBrief(
                project.projectName(),
                truncate(project.description(), MAX_PROJECT_DESCRIPTION_LENGTH),
                toInterviewQa(projectInterviewQueryService.findAnswers(projectId)));
    }

    private void validateProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }

    /**
     * 인터뷰 답변을 AI 가 읽을 문답으로 옮긴다. 순서는 조회가 이미 맞춰 놓았다.
     *
     * <p>빼는 것 둘 — 답을 건너뛴 문항은 추천 근거가 되지 못하고, 질문 문구가 없는 옛 행은
     * 무엇을 물었는지 알 수 없다. 문구가 빈 문항을 그대로 보내면 AI 서버가 422 로 요청 전체를
     * 거절하므로(빈 question 은 스키마 위반), 답변만 남은 행 하나가 추천을 통째로 막는다.
     */
    private static List<InterviewQa> toInterviewQa(List<InterviewAnswerResult> answers) {
        return answers.stream()
                .filter(answer -> isPresent(answer.questionText()) && isPresent(answer.answerText()))
                .map(answer -> new InterviewQa(
                        answer.questionText(), truncate(answer.answerText(), MAX_ANSWER_LENGTH)))
                .toList();
    }

    private static boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

    // 설명 없는 프로젝트는 빈 문자열로 보낸다 — AI 서버의 projectDescription 기본값과 같다.
    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
