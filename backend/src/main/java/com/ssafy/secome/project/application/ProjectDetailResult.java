package com.ssafy.secome.project.application;

import java.time.Instant;

// 프로젝트 상세 조회 응답 값
public record ProjectDetailResult(
        Long projectId,
        String projectName,
        String description,
        // 대표 이미지 주소. 미설정이면 null 이고, 그때 무엇을 보여줄지는 프론트가 정한다.
        // 만료되지 않으므로 응답에 그대로 실어도 낡지 않는다(ADR 0016).
        String imageUrl,
        long memberCount,
        Long createdBy,
        Instant createdAt
) {
}
