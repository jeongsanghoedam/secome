package com.ssafy.secome.project.application;

// 프로젝트 정보 수정 유스케이스의 입력값
public record UpdateProjectCommand(
        Long projectId,
        Long requesterId,
        String projectName,
        String description) {
}
