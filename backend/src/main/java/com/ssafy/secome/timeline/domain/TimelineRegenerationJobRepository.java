package com.ssafy.secome.timeline.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimelineRegenerationJobRepository extends JpaRepository<TimelineRegenerationJob, Long> {

    /**
     * 같은 구간에 이미 도는 잡. 있으면 새로 만들지 않고 <b>그 잡을 그대로 돌려준다</b> —
     * 부르는 쪽이 원한 것("이 주를 다시 만들라")은 이미 일어나는 중이다.
     */
    Optional<TimelineRegenerationJob> findFirstByProjectIdAndPeriodStartAndStatusInOrderByIdDesc(
            Long projectId, LocalDate periodStart, Collection<RegenerationStatus> statuses);

    /** 폴링. 잡은 프로젝트에 묶여 있으므로 projectId 까지 맞아야 남의 프로젝트 잡을 못 읽는다. */
    Optional<TimelineRegenerationJob> findByIdAndProjectId(Long id, Long projectId);
}
