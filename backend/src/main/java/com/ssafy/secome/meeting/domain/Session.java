package com.ssafy.secome.meeting.domain;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "meeting_session")
public class Session {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String topic;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "session_goal", joinColumns = @JoinColumn(name = "session_id"))
    @OrderColumn(name = "goal_order")
    @Column(name = "goal", nullable = false)
    private List<String> goals = new ArrayList<>();

    private Session(String topic, int durationMinutes, List<String> goals) {
        this.topic = topic;
        this.durationMinutes = durationMinutes;
        this.goals = goals;
    }

    public static Session create(String topic, int durationMinutes, List<String> goals) {
        validate(topic, durationMinutes, goals);
        return new Session(topic, durationMinutes, List.copyOf(goals));
    }

    private static void validate(String topic, int durationMinutes, List<String> goals) {
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("세션 주제는 비어 있을 수 없습니다.");
        }
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("세션 소요 시간은 1분 이상이어야 합니다.");
        }
        if (goals == null || goals.isEmpty()) {
            throw new IllegalArgumentException("세션 목표는 최소 1개여야 합니다.");
        }
        for (String goal : goals) {
            if (goal == null || goal.isBlank()) {
                throw new IllegalArgumentException("세션 목표는 비어 있을 수 없습니다.");
            }
        }
    }
}
