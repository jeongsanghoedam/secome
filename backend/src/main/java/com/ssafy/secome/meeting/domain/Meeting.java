package com.ssafy.secome.meeting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "meeting")
public class Meeting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(nullable = false)
    private String title;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "end_started_at")
    private Instant endStartedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Version
    private Long version;

    private Meeting(Long projectId, String title, Instant startAt) {
        this.projectId = projectId;
        this.title = title;
        this.startAt = startAt;
    }

    public static Meeting create(Long projectId, String title, Instant startAt) {
        if (projectId == null) {
            throw new IllegalArgumentException("프로젝트 ID는 필수입니다.");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("회의 제목은 비어 있을 수 없습니다.");
        }
        if (startAt == null) {
            throw new IllegalArgumentException("회의 시작 시각은 필수입니다.");
        }
        return new Meeting(projectId, title, startAt);
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }

    public void beginEnding(Instant now) {
        if (isEnding() || isEnded()) {
            throw new IllegalStateException("이미 종료 절차가 시작된 회의입니다.");
        }
        this.endStartedAt = Objects.requireNonNull(now);
    }

    public boolean isEnding() {
        return endStartedAt != null && endedAt == null;
    }

    public void end(Instant now) {
        if (!isEnding()) {
            throw new IllegalStateException("종료 절차가 시작되지 않았습니다.");
        }
        this.endedAt = Objects.requireNonNull(now);
    }

    public boolean isEnded() {
        return endedAt != null;
    }

    public boolean isJoinClosed() {
        return isEnding() || isEnded();
    }
}
