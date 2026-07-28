package com.ssafy.secome.project.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 프로젝트 정원(10명)이 이미 다 찼을 때
public class ProjectMemberLimitExceededException extends BusinessException {

    public ProjectMemberLimitExceededException(Long projectId) {
        super(ErrorCode.PROJECT_003, "프로젝트 " + projectId + " 는 이미 정원(10명)이 찼습니다.");
    }
}
