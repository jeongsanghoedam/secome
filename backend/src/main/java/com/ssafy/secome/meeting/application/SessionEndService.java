package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SessionEndService {

    private final SessionRepository sessionRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final SessionRecorder sessionRecorder;

    @Transactional
    public SessionResult end(Long meetingId, Long sessionId, Long requesterId) {
        requireHost(meetingId, requesterId);

        Session target = sessionRepository.findById(sessionId)
                .filter(s -> s.getMeetingId().equals(meetingId))
                .orElseThrow(SessionNotFoundException::new);

        target.end(Instant.now());
        sessionRecorder.stop(sessionId);
        return SessionResult.from(target);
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
