package com.ssafy.secome.meeting.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(nullable = false)
    private String title;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "meeting_id", nullable = false)
    @OrderColumn(name = "session_order")
    private List<Session> sessions = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "meeting_id", nullable = false)
    private List<MeetingParticipant> participants = new ArrayList<>();

    private Meeting(Long teamId, String title, Instant startAt, List<Session> sessions) {
        this.teamId = teamId;
        this.title = title;
        this.startAt = startAt;
        this.sessions = sessions;
        this.endAt = startAt.plus(Duration.ofMinutes(totalDurationMinutes(sessions)));
    }

    public static Meeting create(Long teamId, String title, Instant startAt, List<Session> sessions) {
        if (teamId == null) {
            throw new IllegalArgumentException("팀 ID는 필수입니다.");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("회의 제목은 비어 있을 수 없습니다.");
        }
        if (startAt == null) {
            throw new IllegalArgumentException("회의 시작 시각은 필수입니다.");
        }
        if (sessions == null || sessions.isEmpty()) {
            throw new IllegalArgumentException("세션은 최소 1개여야 합니다.");
        }
        return new Meeting(teamId, title, startAt, new ArrayList<>(sessions));
    }

    public void addHost(Long memberId) {
        participants.add(MeetingParticipant.host(memberId));
    }

    public void addParticipant(Long memberId) {
        participants.add(MeetingParticipant.participant(memberId));
    }

    public Optional<MeetingParticipant> findParticipant(Long memberId) {
        return participants.stream()
                .filter(participant -> participant.getMemberId().equals(memberId))
                .findFirst();
    }

    public boolean hasEnded(Instant now) {
        return !now.isBefore(endAt);
    }

    private static long totalDurationMinutes(List<Session> sessions) {
        long total = 0;
        for (Session session : sessions) {
            total += session.getDurationMinutes();
        }
        return total;
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
