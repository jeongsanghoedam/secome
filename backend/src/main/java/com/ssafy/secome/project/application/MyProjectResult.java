package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectRole;

// 내 프로젝트 목록 조회 응답 값 (프로젝트 ID/이름/내 역할/대표 이미지)
public record MyProjectResult(
        Long projectId,
        String projectName,
        ProjectRole role,
        // 미설정이면 null. 목록 화면이 카드마다 주소를 따로 물어보지 않게 여기 실어 보낸다 —
        // 주소가 만료되지 않으므로 목록 응답에 담아도 낡지 않는다(ADR 0016).
        String imageUrl
) {
}
