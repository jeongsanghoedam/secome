package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectRole;

/** 프로젝트 멤버 한 명 — 멤버십(역할)과 회원 프로필을 합친 표현. */
public record ProjectMemberSummary(
        Long memberId,
        String email,
        String name,
        String profileImageUrl,
        ProjectRole role
) {
}
