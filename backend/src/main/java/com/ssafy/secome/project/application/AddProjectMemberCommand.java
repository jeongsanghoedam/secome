package com.ssafy.secome.project.application;

// 멤버 추가 유스케이스의 입력값
public record AddProjectMemberCommand(
        Long projectId,
        Long requesterId,
        Long newMemberId) {
}
