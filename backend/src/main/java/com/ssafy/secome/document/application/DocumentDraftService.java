package com.ssafy.secome.document.application;

import com.ssafy.secome.ai.application.DocumentDrafter;
import com.ssafy.secome.ai.application.DraftSpec;
import com.ssafy.secome.ai.application.GeneratedDraft;
import com.ssafy.secome.ai.application.InterviewQa;
import com.ssafy.secome.ai.application.ProjectBrief;
import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.document.domain.DraftCategoryMapper;
import com.ssafy.secome.project.application.InterviewAnswerResult;
import com.ssafy.secome.project.application.ProjectDetailResult;
import com.ssafy.secome.project.application.ProjectInterviewQueryService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectQueryService;
import java.util.List;
import java.util.regex.Pattern;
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

    // 맨 앞의 H1 한 줄만 지운다. 앞선 빈 줄은 건너뛰고, '#' 뒤 공백이 있어야 H1 이라
    // '#태그' 같은 줄은 걸리지 않는다. 그 공백은 같은 줄 것만([^\S\n]) 받는다 — \s 로 두면
    // 제목이 빈 H1("# \n")에서 개행까지 삼켜 다음 줄 본문을 지운다.
    // 본문 중간의 H1 은 사용자가 쓴 소제목일 수 있어 남긴다.
    private static final Pattern LEADING_H1 = Pattern.compile("^\\s*#[^\\S\\n]+[^\\n]*(\\n|$)");

    private final ProjectQueryService projectQueryService;
    private final ProjectInterviewQueryService projectInterviewQueryService;
    private final ProjectMembershipReader projectMembershipReader;
    private final DocumentDrafter documentDrafter;
    private final DocumentService documentService;

    /**
     * 만들면 좋을 서류를 추천받는다. 저장하는 것이 없어 실패해도 되돌릴 것이 없다.
     *
     * <p>추천이 비어 있어도 정상이다 — 부르는 쪽은 "추천 없음"으로 다룬다.
     */
    public TemplateRecommendation recommendTemplates(Long projectId, Long memberId) {
        return documentDrafter.recommendTemplates(buildBrief(projectId, memberId));
    }

    /**
     * 서류 한 건의 초안을 만들어 문서로 저장한다.
     *
     * <p>저장은 AI 가 성공한 뒤에만 일어나므로 되돌릴 시나리오가 없다. 트랜잭션은
     * {@code documentService.createDocument} 안쪽에만 걸린다 — 수십 초짜리 AI 호출을 트랜잭션에
     * 넣으면 그 시간만큼 커넥션을 물고 있게 된다.
     *
     * <p>저장하는 제목은 <b>AI 응답의 것</b>이다. 요청 제목이 아니다 — 아는 서류면 AI 가 표준
     * 표기로 고쳐 주고, 카테고리도 그 표기를 키로 찾는다.
     */
    public DocumentResult createDraft(Long projectId, Long memberId, DraftSpec spec) {
        GeneratedDraft draft = documentDrafter.generateDraft(buildBrief(projectId, memberId), spec);

        // 저장 포맷이 마크다운이라(ADR 0017) AI 마크다운을 변환 없이 그대로 저장한다.
        // 선두 H1 만 지운다 — 그 제목은 문서 title 로 따로 저장돼 본문에 또 있으면 중복이다.
        // 응답의 content 는 비어 있지 않아도(호출 경계가 검증한다) H1 한 줄뿐이면 결과가 빈다.
        String content = stripLeadingH1(draft.content());
        if (content.isBlank()) {
            throw new EmptyDraftContentException(draft.title());
        }

        return documentService.createDocument(projectId, memberId, new DocumentCreateCommand(
                DraftCategoryMapper.from(draft.title()),
                draft.title(),
                content,
                null));   // 초안은 폴더를 지정하지 않는다 - 루트에 만들어진다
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

    private static String stripLeadingH1(String markdown) {
        if (markdown == null) {
            return "";
        }
        // 앞뒤 공백을 털어 "제목뿐인 본문"이 정확히 빈 문자열이 되게 한다.
        return LEADING_H1.matcher(markdown).replaceFirst("").trim();
    }

    // 설명 없는 프로젝트는 빈 문자열로 보낸다 — AI 서버의 projectDescription 기본값과 같다.
    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
