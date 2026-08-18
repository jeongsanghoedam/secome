package com.ssafy.secome.document.domain;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentRevisionSuggestionRepository extends JpaRepository<DocumentRevisionSuggestion, Long> {

    // 같은 회의에 이미 진행 중인 잡이 있는지 (중복 잡 생성 방지)
    boolean existsByMeetingIdAndStatusIn(Long meetingId, List<RevisionStatus> statuses);

    // 이 회의의 최신 잡이 어떤 jobId인지 알아내는 용도
    Optional<DocumentRevisionSuggestion> findFirstByMeetingIdOrderByCreatedAtDesc(Long meetingId);

    // 특정 잡에 속한 제안 전체 — 폴링 응답
    List<DocumentRevisionSuggestion> findByJobIdOrderByCreatedAtAsc(UUID jobId);

    /**
     * {@code [from, to)} 사이에 <b>만들어진</b> 갱신 중 문서에 반영된 것. 연혁의 "문서 변경" 재료다.
     *
     * <p><b>자르는 기준이 적용 시각이 아니라 생성 시각({@code createdAt})이다.</b> 갱신은 회의 직후
     * 만들어져 곧 적용되므로 둘이 거의 같은 구간에 떨어지고, 생성 시각은 {@code apply()} 뒤에도
     * 안 바뀌어서 구간 배정이 흔들리지 않는다({@code updatedAt} 은 상태가 바뀔 때마다 덮인다).
     * 대신 일요일 늦게 만들어져 월요일에 적용된 갱신은 앞 구간으로 간다 —
     * {@code spec/project-timeline.md} 가 "그 구간에 만들어진 것" 이라고 적은 그대로다.
     *
     * <p>{@code APPLIED} 만 본다 — 거절된 제안은 문서를 바꾸지 않았다. 같은 문서가 여러 번
     * 나올 수 있어 추리는 것은 부르는 쪽 몫이다.
     */
    @Query("SELECT new com.ssafy.secome.document.domain.AppliedRevision(s.documentId, s.documentTitle) "
            + "FROM DocumentRevisionSuggestion s "
            + "WHERE s.projectId = :projectId AND s.status = com.ssafy.secome.document.domain.RevisionStatus.APPLIED "
            + "AND s.createdAt >= :from AND s.createdAt < :to "
            + "ORDER BY s.createdAt")
    List<AppliedRevision> findAppliedIn(
            @Param("projectId") Long projectId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
