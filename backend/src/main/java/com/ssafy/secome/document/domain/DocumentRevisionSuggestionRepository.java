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
     * {@code [from, to)} 사이에 문서로 반영된 갱신. 연혁의 "문서 변경" 재료다.
     *
     * <p>{@code APPLIED} 만 본다 — 거절된 제안은 문서를 바꾸지 않았다. 같은 문서가 여러 번
     * 나올 수 있어 추리는 것은 부르는 쪽 몫이다.
     */
    @Query("SELECT new com.ssafy.secome.document.domain.AppliedRevision(s.documentId, s.documentTitle, s.createdAt) "
            + "FROM DocumentRevisionSuggestion s "
            + "WHERE s.projectId = :projectId AND s.status = com.ssafy.secome.document.domain.RevisionStatus.APPLIED "
            + "AND s.createdAt >= :from AND s.createdAt < :to "
            + "ORDER BY s.createdAt")
    List<AppliedRevision> findAppliedIn(
            @Param("projectId") Long projectId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
