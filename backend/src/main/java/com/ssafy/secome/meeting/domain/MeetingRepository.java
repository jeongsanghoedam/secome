package com.ssafy.secome.meeting.domain;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

    List<Meeting> findByProjectId(Long projectId);

    List<Meeting> findByStartAtBetween(Instant from, Instant to);
}
