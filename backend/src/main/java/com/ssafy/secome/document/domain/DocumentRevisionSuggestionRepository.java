package com.ssafy.secome.document.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRevisionSuggestionRepository extends JpaRepository<DocumentRevisionSuggestion, Long> {

    // 같은 회의에 이미 진행 중인 잡이 있는지 (중복 잡 생성 방지)
    boolean existsByMeetingIdAndStatusIn(Long meetingId, List<RevisionStatus> statuses);

    // 이 회의의 최신 잡이 어떤 jobId인지 알아내는 용도
    Optional<DocumentRevisionSuggestion> findFirstByMeetingIdOrderByCreatedAtDesc(Long meetingId);

    // 특정 잡에 속한 제안 전체 — 폴링 응답
    List<DocumentRevisionSuggestion> findByJobIdOrderByCreatedAtAsc(UUID jobId);
}
