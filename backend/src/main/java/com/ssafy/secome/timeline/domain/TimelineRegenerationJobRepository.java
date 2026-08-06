package com.ssafy.secome.timeline.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimelineRegenerationJobRepository extends JpaRepository<TimelineRegenerationJob, Long> {

    /** 같은 구간에 이미 도는 잡이 있는가 — 중복 요청을 막는다. */
    boolean existsByProjectIdAndPeriodStartAndStatusIn(
            Long projectId, LocalDate periodStart, Collection<RegenerationStatus> statuses);

    /** 폴링. 잡은 프로젝트에 묶여 있으므로 projectId 까지 맞아야 남의 프로젝트 잡을 못 읽는다. */
    Optional<TimelineRegenerationJob> findByIdAndProjectId(Long id, Long projectId);
}
