package com.ssafy.secome.project.application;

// 프로젝트가 존재하지 않을 때
public class ProjectNotFoundException extends RuntimeException {

    public ProjectNotFoundException(Long projectId) {
        super("존재하지 않는 프로젝트입니다: " + projectId);
    }
}
