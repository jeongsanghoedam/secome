package com.ssafy.secome.meeting.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionUtteranceRepository extends JpaRepository<SessionUtterance, Long> {

    /**
     * 다시 변환하기 전에 이전 시도의 결과를 지운다. 이것이 없으면 재시도가 성공했을 때 같은
     * 대화가 두 벌 쌓인다.
     */
    void deleteByTranscriptionId(Long transcriptionId);

    /**
     * 회의 전체 발화를 말한 순서대로. 연관관계 매핑이 없어 ID 로 직접 잇는다
     * (발화 → 대화기록 → 녹음 → 세션).
     *
     * <p>{@code COMPLETED} 만 본다. 변환이 끝나지 않은 대화기록에 딸린 발화는 아직 없거나
     * 이전 시도가 남긴 반쪽이라, 섞으면 회의록이 조용히 빈약해진다.
     */
    @Query("""
            SELECT u FROM SessionUtterance u, SessionTranscription t, SessionRecording r, Session s
            WHERE u.transcriptionId = t.id
              AND t.recordingId = r.id
              AND r.sessionId = s.id
              AND s.meetingId = :meetingId
              AND t.status = com.ssafy.secome.meeting.domain.TranscriptionStatus.COMPLETED
            ORDER BY u.spokenAt
            """)
    List<SessionUtterance> findByMeetingIdOrderBySpokenAt(@Param("meetingId") Long meetingId);
}
