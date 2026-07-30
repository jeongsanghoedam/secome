package com.ssafy.secome.meeting.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionRecordingRepository extends JpaRepository<SessionRecording, Long> {

    Optional<SessionRecording> findBySessionId(Long sessionId);

    /** LiveKit 웹훅은 세션이 아니라 녹음 작업 식별자만 들고 온다. */
    Optional<SessionRecording> findByEgressId(String egressId);
}
