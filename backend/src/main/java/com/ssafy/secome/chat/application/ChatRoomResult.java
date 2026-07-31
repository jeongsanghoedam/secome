package com.ssafy.secome.chat.application;

/**
 * 방 이름은 내려주지 않는다 — chat 은 project 를 읽지 않으므로(규칙 2·3) 프론트가 이미 들고
 * 있는 프로젝트 목록에서 projectId 로 이름을 찾는다.
 */
public record ChatRoomResult(Long chatRoomId, Long projectId) {
}
