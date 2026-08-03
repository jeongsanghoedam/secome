package com.ssafy.secome.document.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRevisionSuggestionRepository extends JpaRepository<DocumentRevisionSuggestion, Long> {

    // 같은 회의에 이미 진행 중인 잡이 있는지 (중복 잡 생성 방지)
    boolean existsByMeetingIdAndStatusIn(Long meetingId, List<RevisionStatus> statuses);
}
