package com.ssafy.secome.chat.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 메시지 한 건. 증가하는 PK 가 시간순 정렬과 커서 페이지네이션의 기준이라, 정렬을 sentAt
 * 에 의존하지 않는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "chat_message")
public class ChatMessage {

    /** 요청 DTO 의 @Size 와 도메인 검증이 같은 값을 보게 하려고 상수로 둔다. */
    public static final int MAX_CONTENT_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chat_room_id", nullable = false)
    private Long chatRoomId;

    @Column(name = "sender_id", nullable = false)
    private Long senderId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    private ChatMessage(Long chatRoomId, Long senderId, String content) {
        this.chatRoomId = chatRoomId;
        this.senderId = senderId;
        this.content = content;
    }

    public static ChatMessage send(Long chatRoomId, Long senderId, String content) {
        if (chatRoomId == null) {
            throw new IllegalArgumentException("채팅방 ID는 필수입니다.");
        }
        if (senderId == null) {
            throw new IllegalArgumentException("보낸 사람 ID는 필수입니다.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("메시지 내용은 비어 있을 수 없습니다.");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("메시지 내용은 " + MAX_CONTENT_LENGTH + "자를 넘을 수 없습니다.");
        }
        return new ChatMessage(chatRoomId, senderId, content);
    }

    @PrePersist
    void onPersist() {
        this.sentAt = Instant.now();
    }
}
