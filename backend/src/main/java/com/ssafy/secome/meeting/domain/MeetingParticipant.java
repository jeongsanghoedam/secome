package com.ssafy.secome.meeting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "meeting_participant")
public class MeetingParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ParticipantRole role;

    @Version
    private Long version;

    private MeetingParticipant(Long meetingId, Long memberId, ParticipantRole role) {
        this.meetingId = meetingId;
        this.memberId = memberId;
        this.role = role;
    }

    public static MeetingParticipant host(Long meetingId, Long memberId) {
        return new MeetingParticipant(meetingId, memberId, ParticipantRole.HOST);
    }

    public static MeetingParticipant participant(Long meetingId, Long memberId) {
        return new MeetingParticipant(meetingId, memberId, ParticipantRole.PARTICIPANT);
    }

    public void promoteToHost() {
        this.role = ParticipantRole.HOST;
    }

    public void demoteToParticipant() {
        this.role = ParticipantRole.PARTICIPANT;
    }
}
