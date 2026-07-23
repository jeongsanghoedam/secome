package com.ssafy.secome.project.application;

// 멤버 제거(강제 퇴출/자진 탈퇴) 유스케이스의 입력값
public record RemoveProjectMemberCommand(
        Long projectId,
        Long requesterId,
        Long targetMemberId) {
}
