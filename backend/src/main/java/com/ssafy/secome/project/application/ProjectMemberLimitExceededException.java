package com.ssafy.secome.project.application;

// 프로젝트 정원(10명)이 이미 다 찼을 때
public class ProjectMemberLimitExceededException extends RuntimeException {

    public ProjectMemberLimitExceededException(Long projectId) {
        super("프로젝트 " + projectId + " 는 이미 정원(10명)이 찼습니다.");
    }
}
