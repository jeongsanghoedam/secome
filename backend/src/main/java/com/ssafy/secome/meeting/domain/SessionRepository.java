package com.ssafy.secome.meeting.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionRepository extends JpaRepository<Session, Long> {

    List<Session> findByMeetingId(Long meetingId);

    void deleteByMeetingId(Long meetingId);
}
