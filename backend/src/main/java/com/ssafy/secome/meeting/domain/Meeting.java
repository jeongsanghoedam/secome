package com.ssafy.secome.meeting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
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

    // "지금 시작" 요청이 네트워크 지연으로 과거가 되는 것을 허용하는 여유. 현재로부터 3분전까지는 과거가 아님.
    private static final Duration CLOCK_SKEW_TOLERANCE = Duration.ofMinutes(3);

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

    @Column(name = "canceled_at")
    private Instant canceledAt;

    @Version
    private Long version;

    private Meeting(Long projectId, String title, Instant startAt) {
        this.projectId = projectId;
        this.title = title;
        this.startAt = startAt;
    }

    public static Meeting create(Long projectId, String title, Instant startAt, Instant now) {
        if (projectId == null) {
            throw new IllegalArgumentException("프로젝트 ID는 필수입니다.");
        }
        requireTitle(title);
        requireFutureStartAt(startAt, now);
        return new Meeting(projectId, title, startAt);
    }

    private static void requireTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("회의 제목은 비어 있을 수 없습니다.");
        }
    }

    private static void requireFutureStartAt(Instant startAt, Instant now) {
        if (startAt == null) {
            throw new IllegalArgumentException("회의 시작 시각은 필수입니다.");
        }
        if (startAt.isBefore(now.minus(CLOCK_SKEW_TOLERANCE))) {
            throw new MeetingStartTimeInPastException();
        }
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }

    public void changeTitle(String title) {
        requireScheduled();
        requireTitle(title);
        this.title = title;
    }

    public void reschedule(Instant startAt, Instant now) {
        requireScheduled();
        requireFutureStartAt(startAt, now);
        this.startAt = startAt;
    }

    public void cancel(Instant now) {
        requireScheduled();
        this.canceledAt = Objects.requireNonNull(now);
    }

    public boolean isCanceled() {
        return canceledAt != null;
    }

    // 종료·취소되지 않은 상태에서만 수정·취소가 가능하다.
    // TODO: spec(meeting-reservation.md)은 "시작 전에만" 수정·취소가 가능하다고 적지만 여기서는
    // 시작을 보지 않아, 시작 시각이 지나 세션이 진행 중인 회의도 수정·취소된다. 강제할 수단이
    // 없는 것이기도 하다 — ADR 0008 이후 이 도메인에는 "시작됨" 상태가 없고 예정 시각 경과는
    // 회의 상태를 바꾸지 않는다. 좁힐지(새 ADR) spec 문구를 고칠지 정해야 한다. 그때까지는
    // 진행 중 회의도 취소될 수 있다고 보고, 취소 시 진행 중 세션과 녹음을 함께 정리한다.
    public boolean isModifiable() {
        return !isEnding() && !isEnded() && !isCanceled();
    }

    private void requireScheduled() {
        if (!isModifiable()) {
            throw new MeetingNotModifiableException();
        }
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
        return isEnding() || isEnded() || isCanceled();
    }

    // 아직 입장 창이 열리기 전 (startAt - joinLead 이전).
    public boolean isNotYetJoinable(Instant now, Duration joinLead) {
        return now.isBefore(startAt.minus(joinLead));
    }
}
