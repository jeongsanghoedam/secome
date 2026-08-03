package com.ssafy.secome.meeting.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionRepository extends JpaRepository<Session, Long> {

    List<Session> findByMeetingId(Long meetingId);

    /**
     * 회의에 속한 세션들이 녹음·변환 중 어디까지 왔는가. 회의 하나의 대화 로그 상태를 정하는
     * 재료다({@link MeetingTranscriptStatus#of}).
     *
     * <p>{@code LEFT JOIN} 이라야 한다. 시작하지 않은 세션은 녹음이 없고 파일이 올라오기 전인
     * 녹음은 대화기록이 없는데, 그것도 "아직 안 끝난 세션"으로 세어야 한다. 안쪽 조인이면
     * 조용히 빠져서 회의가 실제보다 먼저 {@code READY} 로 보인다.
     */
    @Query("""
            SELECT new com.ssafy.secome.meeting.domain.SessionTranscriptProgress(r.status, t.status)
            FROM Session s
            LEFT JOIN SessionRecording r ON r.sessionId = s.id
            LEFT JOIN SessionTranscription t ON t.recordingId = r.id
            WHERE s.meetingId = :meetingId
            """)
    List<SessionTranscriptProgress> findTranscriptProgressByMeetingId(@Param("meetingId") Long meetingId);

    List<Session> findByMeetingIdOrderById(Long meetingId);

    List<Session> findByMeetingIdIn(Collection<Long> meetingIds);

    List<Session> findByMeetingIdAndStatus(Long meetingId, SessionStatus status);

    boolean existsByIdAndMeetingId(Long id, Long meetingId);

    void deleteByMeetingId(Long meetingId);
}
