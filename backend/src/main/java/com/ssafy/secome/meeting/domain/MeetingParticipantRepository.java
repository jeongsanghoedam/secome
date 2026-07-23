package com.ssafy.secome.meeting.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipant, Long> {

    List<MeetingParticipant> findByMeetingId(Long meetingId);

    List<MeetingParticipant> findByMeetingIdIn(Collection<Long> meetingIds);

    // 회의록 조회/수정 권한 확인용 (MeetingParticipationReader)
    boolean existsByMeetingIdAndMemberId(Long meetingId, Long memberId);
}
