package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectInterviewAnswer;
import com.ssafy.secome.project.domain.ProjectInterviewAnswerRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 인터뷰 문답을 다른 도메인에 읽혀 주는 창구.
 *
 * <p>인터뷰 답변은 project 소유라, 문서 도메인이 {@link ProjectInterviewAnswerRepository} 를 직접
 * 잡으면 도메인 간 대화 규칙이 깨진다(AGENTS.md 규칙 2). {@link ProjectMembershipReader} 와 같은
 * 성격의 얇은 층이다.
 *
 * <p>걸러내거나 자르지 않고 저장된 그대로 준다. 빈 답변 제외·길이 절단 같은 규칙은 AI 페이로드를
 * 만드는 쪽의 사정이라 그쪽 한 곳에 모아 둔다.
 */
@Service
@RequiredArgsConstructor
public class ProjectInterviewQueryService {

    private final ProjectInterviewAnswerRepository projectInterviewAnswerRepository;

    // 인터뷰를 진행한 순서 그대로. 인터뷰를 건너뛴 프로젝트면 빈 목록이다.
    @Transactional(readOnly = true)
    public List<InterviewAnswerResult> findAnswers(Long projectId) {
        return projectInterviewAnswerRepository.findByProjectIdOrderBySortOrderAsc(projectId).stream()
                .map(answer -> new InterviewAnswerResult(answer.getQuestionText(), answer.getAnswerText()))
                .toList();
    }
}
