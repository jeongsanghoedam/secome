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
 * 프로젝트의 기본 그룹 채팅방. 프로젝트당 하나뿐이라 "기본 방" 여부를 나타내는 컬럼은 두지
 * 않는다 — 유니크 제약이 그 자체로 "프로젝트 X 의 방"을 유일하게 만든다.
 *
 * <p>projectId 는 값으로만 들고 있다. chat 은 project 를 import 하지 않는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "chat_room",
        uniqueConstraints = @UniqueConstraint(name = "uk_chat_room_project_id", columnNames = "project_id")
)
public class ChatRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private ChatRoom(Long projectId) {
        this.projectId = projectId;
    }

    public static ChatRoom createFor(Long projectId) {
        if (projectId == null) {
            throw new IllegalArgumentException("프로젝트 ID는 필수입니다.");
        }
        return new ChatRoom(projectId);
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
