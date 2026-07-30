package com.ssafy.secome.meeting.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MeetingReferenceDocumentRepository extends JpaRepository<MeetingReferenceDocument, Long> {

    List<MeetingReferenceDocument> findByMeetingId(Long meetingId);

    boolean existsByDocumentId(UUID documentId);

    void deleteByMeetingId(Long meetingId);
}
