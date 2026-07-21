package com.ssafy.secome.meeting.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

    @Transactional(readOnly = true)
    @Query("select distinct m from Meeting m join fetch m.participants where m.id = :id")
    Optional<Meeting> findByIdWithParticipants(@Param("id") Long id);
}
