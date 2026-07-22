package com.ssafy.secome.meeting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "meeting_reference_document")
public class MeetingReferenceDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    // TODO: documentId 는 문서 아카이브 도메인의 식별자. 존재 검증은 해당 도메인 구현 후 추가한다.
    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    private MeetingReferenceDocument(Long meetingId, UUID documentId) {
        this.meetingId = meetingId;
        this.documentId = documentId;
    }

    public static MeetingReferenceDocument create(Long meetingId, UUID documentId) {
        if (meetingId == null) {
            throw new IllegalArgumentException("회의 ID는 필수입니다.");
        }
        if (documentId == null) {
            throw new IllegalArgumentException("문서 ID는 필수입니다.");
        }
        return new MeetingReferenceDocument(meetingId, documentId);
    }
}
