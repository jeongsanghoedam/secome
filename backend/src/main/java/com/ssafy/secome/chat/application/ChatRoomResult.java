package com.ssafy.secome.chat.application;

/**
 * 방 이름은 내려주지 않는다 — chat 은 project 를 읽지 않으므로(규칙 2·3) 프론트가 이미 들고
 * 있는 프로젝트 목록에서 projectId 로 이름을 찾는다.
 *
 * @param unreadCount       배지용 — 남이 보낸, 내가 안 본 메시지 수
 * @param lastReadMessageId "여기까지 읽음" 구분선용 — 개수만으로는 선을 어디 그을지 모른다.
 *                          아직 아무것도 안 읽었으면(빈 방 합류) null
 */
public record ChatRoomResult(Long chatRoomId, Long projectId, long unreadCount, Long lastReadMessageId) {
}
