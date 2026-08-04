package com.ssafy.secome.minutes.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeetingMinutesRepository extends JpaRepository<MeetingMinutes, Long> {

    Optional<MeetingMinutes> findByMeetingId(Long meetingId);

    /**
     * 휴지통에 있는 회의록을 되살린다. 돌려주는 값은 영향 행 수 — 0 이면 복구할 것이 없다.
     *
     * <p>네이티브인 이유: {@code @SQLRestriction} 이 JPA 조회에서 지워진 행을 걸러 버려,
     * 엔티티로는 읽을 수도 고칠 수도 없다. 복구는 읽을 필요가 없는 UPDATE 한 줄이라
     * 필터를 타지 않는 네이티브로 우회한다.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE meeting_minutes SET deleted_at = NULL "
            + "WHERE meeting_id = :meetingId AND deleted_at IS NOT NULL", nativeQuery = true)
    int restoreByMeetingId(@Param("meetingId") Long meetingId);
}
