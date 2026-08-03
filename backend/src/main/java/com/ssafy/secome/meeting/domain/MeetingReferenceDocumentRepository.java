package com.ssafy.secome.meeting.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MeetingReferenceDocumentRepository extends JpaRepository<MeetingReferenceDocument, Long> {

    List<MeetingReferenceDocument> findByMeetingId(Long meetingId);

    void deleteByMeetingId(Long meetingId);
}
