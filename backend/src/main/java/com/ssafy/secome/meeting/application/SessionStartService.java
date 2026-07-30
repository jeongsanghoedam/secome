package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import com.ssafy.secome.meeting.domain.SessionStatus;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SessionStartService {

    private final SessionRepository sessionRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final SessionRecorder sessionRecorder;

    @Transactional
    public SessionResult start(Long meetingId, Long sessionId, Long requesterId) {
        requireHost(meetingId, requesterId);

        List<Session> sessions = sessionRepository.findByMeetingIdOrderById(meetingId);
        Session target = findSession(sessions, sessionId);
        requirePrecedingSessionsEnded(sessions, target);

        target.start(Instant.now());
        sessionRecorder.start(meetingId, sessionId);
        return SessionResult.from(target);
    }

    private Session findSession(List<Session> sessions, Long sessionId) {
        return sessions.stream()
                .filter(s -> s.getId().equals(sessionId))
                .findFirst()
                .orElseThrow(SessionNotFoundException::new);
    }

    private void requirePrecedingSessionsEnded(List<Session> sessions, Session target) {
        boolean anyPrecedingNotEnded = sessions.stream()
                .filter(s -> s.getId() < target.getId())
                .anyMatch(s -> s.getStatus() != SessionStatus.ENDED);
        if (anyPrecedingNotEnded) {
            throw new SessionOutOfOrderException();
        }
    }

    private void requireHost(Long meetingId, Long requesterId) {
        MeetingParticipant caller = meetingParticipantRepository.findByMeetingId(meetingId).stream()
                .filter(p -> p.getMemberId().equals(requesterId))
                .findFirst()
                .orElseThrow(NotHostException::new);
        if (caller.getRole() != ParticipantRole.HOST) {
            throw new NotHostException();
        }
    }
}
