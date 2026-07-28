package com.ssafy.secome.project.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 프로젝트가 존재하지 않을 때
public class ProjectNotFoundException extends BusinessException {

    public ProjectNotFoundException(Long projectId) {
        super(ErrorCode.PROJECT_006, "존재하지 않는 프로젝트입니다: " + projectId);
    }
}
