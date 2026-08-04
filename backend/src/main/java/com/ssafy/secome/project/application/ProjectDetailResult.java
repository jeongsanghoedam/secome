package com.ssafy.secome.project.application;

import java.time.Instant;

// 프로젝트 상세 조회 응답 값
public record ProjectDetailResult(
        Long projectId,
        String projectName,
        String description,
        String imageUrl,
        long memberCount,
        Long createdBy,
        Instant createdAt
) {
}
