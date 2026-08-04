package com.ssafy.secome.meeting.domain;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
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

    /**
     * 대화 로그 한 페이지. {@code sessionId} 를 주면 그 안건 구간만, 커서를 주면 그 뒤부터.
     *
     * <p>커서가 <b>(말한 시각, ID) 쌍</b>인 이유: 정렬은 시각순인데 ID 는 저장된 순서다. 변환을
     * 재시도해 성공하면 그 세션 발화를 지우고 다시 넣으므로 ID 가 새로 발급돼, 나중에 말한 발화가
     * 더 작은 ID 를 가질 수 있다. ID 만으로 자르면 그 사이 발화가 통째로 건너뛰어진다.
     *
     * <p>같은 시각에 두 발화가 있을 수 있어 ID 를 두 번째 기준으로 둔다. 그러지 않으면 순서가
     * 매번 달라져 페이지 경계에서 하나가 사라지거나 두 번 나온다.
     *
     * <p>커서 없음을 검사할 때 {@code CAST(... AS Instant)} 를 씌우는 이유: PostgreSQL 은
     * 파라미터 타입을 그 파라미터가 쓰인 자리에서 알아내는데 {@code ? IS NULL} 은 알려주는 게
     * 없고, JDBC 드라이버도 null 시각만은 타입을 비워 보낸다(null {@code Long} 은 보낸다).
     * 그래서 캐스트가 없으면 첫 페이지 조회가 통째로 실패한다 — {@code could not determine
     * data type}. H2 는 이걸 따지지 않아 테스트로는 드러나지 않는다.
     */
    @Query("""
            SELECT new com.ssafy.secome.meeting.domain.MeetingUtterance(u.id, s.id, u.spokenAt, u.endedAt, u.text)
            FROM SessionUtterance u, SessionTranscription t, SessionRecording r, Session s
            WHERE u.transcriptionId = t.id
              AND t.recordingId = r.id
              AND r.sessionId = s.id
              AND s.meetingId = :meetingId
              AND t.status = com.ssafy.secome.meeting.domain.TranscriptionStatus.COMPLETED
              AND (:sessionId IS NULL OR s.id = :sessionId)
              AND (CAST(:cursorSpokenAt AS Instant) IS NULL
                   OR u.spokenAt > :cursorSpokenAt
                   OR (u.spokenAt = :cursorSpokenAt AND u.id > :cursorId))
            ORDER BY u.spokenAt, u.id
            """)
    List<MeetingUtterance> findPageByMeetingId(
            @Param("meetingId") Long meetingId,
            @Param("sessionId") Long sessionId,
            @Param("cursorSpokenAt") Instant cursorSpokenAt,
            @Param("cursorId") Long cursorId,
            Pageable pageable);
}
