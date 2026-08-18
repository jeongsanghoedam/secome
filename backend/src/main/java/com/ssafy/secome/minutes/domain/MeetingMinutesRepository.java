package com.ssafy.secome.minutes.domain;

import java.util.Collection;
import java.util.List;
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

    /**
     * 회의록의 세 가지 상태를 한 번에 판별한다 — 없음(empty) / 살아 있음(false) / 지워짐(true).
     *
     * <p>생성 전 검사용. {@code findByMeetingId} 는 필터 때문에 지워진 회의록을 못 봐서,
     * 그대로 쓰면 검사를 통과한 뒤 AI 호출(최대 3분)까지 마치고 나서야 유니크 제약에 걸린다.
     * 지워진 행까지 보는 네이티브로 AI 호출 전에 끊는다.
     */
    @Query(value = "SELECT deleted_at IS NOT NULL FROM meeting_minutes "
            + "WHERE meeting_id = :meetingId", nativeQuery = true)
    Optional<Boolean> findDeletedFlagByMeetingId(@Param("meetingId") Long meetingId);

    // 그래프 조회용. 프로젝트의 회의 전부에 대해 회의록을 한 번에 읽는다(회의당 조회하면 N+1)
    // (@SQLRestriction 이 적용되므로 소프트 삭제된 회의록은 자동으로 빠진다)
    List<MeetingMinutes> findByMeetingIdIn(Collection<Long> meetingIds);
}
