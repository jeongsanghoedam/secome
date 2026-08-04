package com.ssafy.secome.project.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 누적 문답이 상한을 넘길 때. 요청 형식이 틀린 게(400) 아니라 리소스의 현재 상태와 충돌하는
// 요청이라 409 다 — 프로젝트 정원 초과(PROJECT_003)와 같은 계열.
public class InterviewAnswerLimitExceededException extends BusinessException {

    public InterviewAnswerLimitExceededException(Long projectId, int current, int adding) {
        super(ErrorCode.PROJECT_011,
                "프로젝트 " + projectId + " 의 인터뷰 문답이 상한을 넘습니다. 기존 " + current + " + 신규 " + adding
                        + " > " + ProjectInterviewPolicy.MAX_ANSWER_COUNT);
    }
}
