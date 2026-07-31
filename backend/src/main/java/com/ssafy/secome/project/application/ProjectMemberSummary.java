package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectRole;

/**
 * 프로젝트 멤버 한 명 — 멤버십(역할)과 회원 프로필을 합친 표현.
 *
 * <p>{@code online} 은 저장된 값이 아니라 조회 시점의 WS 연결 여부다. 인메모리라 조회할 때마다
 * 달라질 수 있고, 서버가 재시작하면 전원 오프라인에서 다시 쌓인다.
 */
public record ProjectMemberSummary(
        Long memberId,
        String email,
        String name,
        String profileImageUrl,
        ProjectRole role,
        boolean online
) {
}
