package com.ssafy.secome.meeting.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SessionRecordingRepository extends JpaRepository<SessionRecording, Long> {

    Optional<SessionRecording> findBySessionId(Long sessionId);

    /** LiveKit 웹훅은 세션이 아니라 녹음 작업 식별자만 들고 온다. */
    Optional<SessionRecording> findByEgressId(String egressId);

    /**
     * 파일이 준비됐는데 아직 대기열에 오르지 않은 녹음. 스케줄러가 이걸로 변환 일감을 만든다.
     *
     * <p>일감을 웹훅이 선언하지 않고 여기서 파생시키므로, 녹음이 <b>어떤 경로로</b> 완료됐든
     * 결국 집힌다 — 웹훅이 놓친 것도, 손으로 넣은 것도, 이 기능이 생기기 전의 것도.
     */
    @Query("""
            SELECT r.id FROM SessionRecording r
            WHERE r.status = com.ssafy.secome.meeting.domain.RecordingStatus.COMPLETED
              AND NOT EXISTS (
                  SELECT 1 FROM SessionTranscription t WHERE t.recordingId = r.id)
            """)
    List<Long> findTranscribableWithoutTranscription(Pageable pageable);
}
