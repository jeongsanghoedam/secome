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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "meeting_id", nullable = false)
    @OrderColumn(name = "session_order")
    private List<Session> sessions = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "meeting_id", nullable = false)
    private List<MeetingParticipant> participants = new ArrayList<>();

    private Meeting(Long teamId, String title, Instant startAt) {
        this.teamId = teamId;
        this.title = title;
        this.startAt = startAt;
    }

    public static Meeting create(Long teamId, String title, Instant startAt) {
        if (teamId == null) {
            throw new IllegalArgumentException("팀 ID는 필수입니다.");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("회의 제목은 비어 있을 수 없습니다.");
        }
        if (startAt == null) {
            throw new IllegalArgumentException("회의 시작 시각은 필수입니다.");
        }
        return new Meeting(teamId, title, startAt);
    }

    public void addHost(Long memberId) {
        participants.add(MeetingParticipant.host(memberId));
    }

    public void addParticipant(Long memberId) {
        participants.add(MeetingParticipant.participant(memberId));
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
