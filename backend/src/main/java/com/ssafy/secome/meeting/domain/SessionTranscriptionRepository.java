package com.ssafy.secome.meeting.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SessionTranscriptionRepository extends JpaRepository<SessionTranscription, Long> {

    Optional<SessionTranscription> findByRecordingId(Long recordingId);

    /**
     * 아직 끝나지 않은 것을 오래 기다린 순서로 준다.
     *
     * <p>여기서 걸러내지 않고 {@code PENDING}·{@code RUNNING} 을 통째로 가져오는 이유는, 버려진
     * 선점을 되찾는 기준이 {@link SessionTranscription#isPickable} 에 이미 있기 때문이다. 같은
     * 규칙을 SQL 에도 쓰면 둘 중 하나만 고쳤을 때 조용히 어긋난다.
     *
     * <p>조건이 부분 인덱스({@code idx_session_transcription_unfinished})와 같은 모양이라,
     * 끝난 행이 아무리 쌓여도 이 조회 비용은 그대로다.
     */
    @Query("""
            SELECT t FROM SessionTranscription t
            WHERE t.status IN (
                com.ssafy.secome.meeting.domain.TranscriptionStatus.PENDING,
                com.ssafy.secome.meeting.domain.TranscriptionStatus.RUNNING)
            ORDER BY t.updatedAt
            """)
    List<SessionTranscription> findUnfinished(Pageable pageable);
}
