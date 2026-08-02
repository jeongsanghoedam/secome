package com.ssafy.secome.chat.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * "누가 어느 방의 멤버인가". 읽기(구독·조회)와 쓰기(전송) 권한이 전부 이 줄의 존재 여부
 * 하나로 결정된다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "chat_room_member",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_chat_room_member_chat_room_id_member_id",
                columnNames = {"chat_room_id", "member_id"})
)
public class ChatRoomMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chat_room_id", nullable = false)
    private Long chatRoomId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    /**
     * 내 읽음 위치(마지막으로 읽은 메시지 id). 메시지 없는 방에 합류하면 NULL.
     * setter 없음 — 갱신은 리포지토리의 단조 증가 조건부 UPDATE 로만 한다.
     */
    @Column(name = "last_read_message_id")
    private Long lastReadMessageId;

    private ChatRoomMember(Long chatRoomId, Long memberId, Long lastReadMessageId) {
        this.chatRoomId = chatRoomId;
        this.memberId = memberId;
        this.lastReadMessageId = lastReadMessageId;
    }

    /**
     * @param lastReadMessageId 시작 읽음 위치 — 합류 시점의 방 MAX(id). 합류 이전 대화는
     *                          "내 안 읽은 것"이 아니다. 메시지 없는 방이면 null.
     */
    public static ChatRoomMember join(Long chatRoomId, Long memberId, Long lastReadMessageId) {
        if (chatRoomId == null) {
            throw new IllegalArgumentException("채팅방 ID는 필수입니다.");
        }
        if (memberId == null) {
            throw new IllegalArgumentException("회원 ID는 필수입니다.");
        }
        return new ChatRoomMember(chatRoomId, memberId, lastReadMessageId);
    }

    @PrePersist
    void onPersist() {
        this.joinedAt = Instant.now();
    }
}
