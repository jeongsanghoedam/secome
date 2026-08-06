package com.ssafy.secome.timeline.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimelineEntryRepository extends JpaRepository<TimelineEntry, Long> {

    Optional<TimelineEntry> findByProjectIdAndPeriodStartAndKind(
            Long projectId, LocalDate periodStart, EntryKind kind);

    /** 연혁 화면은 최근 구간부터 훑는다. */
    List<TimelineEntry> findByProjectIdOrderByPeriodStartDesc(Long projectId);
}
