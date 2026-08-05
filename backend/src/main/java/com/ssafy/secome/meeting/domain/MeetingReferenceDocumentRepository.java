package com.ssafy.secome.meeting.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MeetingReferenceDocumentRepository extends JpaRepository<MeetingReferenceDocument, Long> {

    List<MeetingReferenceDocument> findByMeetingId(Long meetingId);

    // 그래프 조회용. 프로젝트의 회의 전부에 대해 참고 문서를 한 번에 읽는다(회의당 조회하면 N+1)
    List<MeetingReferenceDocument> findByMeetingIdIn(Collection<Long> meetingIds);

    void deleteByMeetingId(Long meetingId);
}
