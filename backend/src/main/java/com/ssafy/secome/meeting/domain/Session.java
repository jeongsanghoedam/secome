package com.ssafy.secome.meeting.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.BatchSize;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "meeting_session")
public class Session {

    private static final int MIN_DURATION_MINUTES = 3;
    private static final int MAX_GOALS = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    @Column(nullable = false)
    private String topic;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @ElementCollection(fetch = FetchType.LAZY)
    @BatchSize(size = 10)
    @CollectionTable(name = "session_goal", joinColumns = @JoinColumn(name = "session_id"))
    @OrderColumn(name = "goal_order")
    @Column(name = "goal", nullable = false)
    private List<String> goals = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status = SessionStatus.NOT_STARTED;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(columnDefinition = "TEXT")
    private String summary;

    private Session(Long meetingId, String topic, int durationMinutes, List<String> goals) {
        this.meetingId = meetingId;
        this.topic = topic;
        this.durationMinutes = durationMinutes;
        this.goals = goals;
    }

    public static Session create(Long meetingId, String topic, int durationMinutes, List<String> goals) {
        validate(meetingId, topic, durationMinutes, goals);
        return new Session(meetingId, topic, durationMinutes, List.copyOf(goals));
    }

    private static void validate(Long meetingId, String topic, int durationMinutes, List<String> goals) {
        if (meetingId == null) {
            throw new IllegalArgumentException("회의 ID는 필수입니다.");
        }
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("세션 주제는 비어 있을 수 없습니다.");
        }
        if (durationMinutes < MIN_DURATION_MINUTES) {
            throw new IllegalArgumentException("세션 소요 시간은 " + MIN_DURATION_MINUTES + "분 이상이어야 합니다.");
        }
        if (goals == null || goals.isEmpty()) {
            throw new IllegalArgumentException("세션 목표는 최소 1개여야 합니다.");
        }
        if (goals.size() > MAX_GOALS) {
            throw new IllegalArgumentException("세션 목표는 최대 " + MAX_GOALS + "개까지 가능합니다.");
        }
        for (String goal : goals) {
            if (goal == null || goal.isBlank()) {
                throw new IllegalArgumentException("세션 목표는 비어 있을 수 없습니다.");
            }
        }
    }

    public void start(Instant now) {
        if (status != SessionStatus.NOT_STARTED) {
            throw new SessionNotModifiableException();
        }
        Objects.requireNonNull(now);
        this.status = SessionStatus.IN_PROGRESS;
        this.startedAt = now;
    }

    public void end(Instant now) {
        if (status != SessionStatus.IN_PROGRESS) {
            throw new SessionNotModifiableException();
        }
        Objects.requireNonNull(now);
        this.status = SessionStatus.ENDED;
        this.endedAt = now;
    }

    // AI가 만든 이 세션의 요약을 기록한다 (섹션 분석 완료 시점, 티켓 1/5의 전제).
    public void recordSummary(String summary) {
        if (summary == null || summary.isBlank()) {
            throw new IllegalArgumentException("세션 요약은 비어 있을 수 없습니다.");
        }
        this.summary = summary;
    }
}
