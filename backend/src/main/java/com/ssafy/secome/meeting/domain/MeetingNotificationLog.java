package com.ssafy.secome.meeting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * "이 회의의 이 알림은 이미 보냈다"는 기록. 스케줄러가 매분 폴링해도 중복 발송하지 않게 하는 유일한 근거.
 * (meetingId, type) 유니크로 재시작·중복 폴링에도 한 번만 나가도록 보장한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "meeting_notification_log",
        uniqueConstraints = @UniqueConstraint(columnNames = {"meeting_id", "type"})
)
public class MeetingNotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MeetingNotificationType type;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    private MeetingNotificationLog(Long meetingId, MeetingNotificationType type) {
        this.meetingId = meetingId;
        this.type = type;
    }

    public static MeetingNotificationLog of(Long meetingId, MeetingNotificationType type) {
        return new MeetingNotificationLog(meetingId, type);
    }

    @PrePersist
    void onPersist() {
        this.sentAt = Instant.now();
    }
}
