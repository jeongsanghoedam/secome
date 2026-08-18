package com.ssafy.secome.ai.application;

import com.ssafy.secome.project.application.ProjectMembershipReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 프로젝트에 대해 물으면 답한다.
 *
 * <p><b>멤버십을 여기서 막아야 한다.</b> AI 서버에는 인증이 없고, 비멤버가 물어도 {@code 403} 이
 * 아니라 {@code 200} 과 함께 "접근 권한이 없습니다" 라는 자연어 문장을 돌려준다. 상태 코드로
 * 구분할 수 없으니, 우리가 막지 않으면 프론트가 이것을 오류로 인지할 방법이 없다.
 */
@Service
@RequiredArgsConstructor
public class ProjectAssistantService {

    private final ProjectMembershipReader projectMembershipReader;
    private final ProjectAssistant projectAssistant;
    private final AiCallLimiter aiCallLimiter;

    /**
     * 트랜잭션을 걸지 않는다. 멤버십 확인은 쿼리 한 번이고, 그 뒤가 최대 30초짜리 바깥 호출이라
     * 한 트랜잭션으로 묶으면 답을 기다리는 동안 DB 커넥션을 쥐고 있게 된다.
     */
    public String answer(AssistantQuestion question) {
        if (!projectMembershipReader.isMember(question.projectId(), question.memberId())) {
            throw new NotProjectMemberException(question.projectId(), question.memberId());
        }
        // 멤버십 뒤에 센다. 비멤버는 AI 에 닿지 않으니 한도를 쓸 이유가 없다 — 남의 프로젝트
        // 번호를 찍어 본 사람이 자기 한도를 잃으면 엉뚱한 곳에서 막힌다.
        aiCallLimiter.requireWithinLimit(question.memberId());
        return projectAssistant.answer(question);
    }
}
