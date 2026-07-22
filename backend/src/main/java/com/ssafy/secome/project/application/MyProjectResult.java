package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectRole;

// 내 프로젝트 목록 조회 응답 값 (프로젝트 ID/이름/내 역할)
public record MyProjectResult(Long projectId, String projectName, ProjectRole role) {
}
