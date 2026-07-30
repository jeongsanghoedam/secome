package com.ssafy.secome.meeting.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionRepository extends JpaRepository<Session, Long> {

    List<Session> findByMeetingId(Long meetingId);

    List<Session> findByMeetingIdOrderById(Long meetingId);

    List<Session> findByMeetingIdIn(Collection<Long> meetingIds);

    List<Session> findByMeetingIdAndStatus(Long meetingId, SessionStatus status);

    void deleteByMeetingId(Long meetingId);
}
