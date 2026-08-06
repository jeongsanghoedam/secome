package com.ssafy.secome.meeting.domain;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

    List<Meeting> findByProjectId(Long projectId);

    List<Meeting> findByStartAtBetween(Instant from, Instant to);

    /**
     * 한 프로젝트에서 {@code [from, to)} 사이에 시작한 회의. 연혁이 구간을 채울 때 쓴다.
     *
     * <p>끝을 여는 것이 중요하다 — {@code Between} 은 양끝을 포함해서 구간 경계의 회의가 두 주에
     * 모두 들어간다.
     */
    @Query("SELECT m FROM Meeting m "
            + "WHERE m.projectId = :projectId AND m.startAt >= :from AND m.startAt < :to "
            + "ORDER BY m.startAt")
    List<Meeting> findByProjectIdStartedIn(
            @Param("projectId") Long projectId,
            @Param("from") Instant from,
            @Param("to") Instant to);
}
