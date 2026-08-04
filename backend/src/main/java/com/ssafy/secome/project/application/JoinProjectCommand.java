package com.ssafy.secome.project.application;

// 초대 코드로 합류하는 유스케이스의 입력값 (요청자가 곧 합류 대상이다)
public record JoinProjectCommand(
        String inviteCode,
        Long requesterId) {
}
