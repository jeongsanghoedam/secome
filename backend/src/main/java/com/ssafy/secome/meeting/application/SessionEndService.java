package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import com.ssafy.secome.meeting.domain.SessionStatus;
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

    // 회의가 끝나면 진행 중이던 세션도 함께 끝난다. 호출자(MeetingEndService)가 이미 호스트를 확인했다.
    // 남은 세션이 없으면 아무것도 하지 않으므로 /end 재호출 시 그대로 다시 불러도 안전하다.
    @Transactional
    public void endInProgress(Long meetingId, Instant now) {
        sessionRepository.findByMeetingIdAndStatus(meetingId, SessionStatus.IN_PROGRESS)
                .forEach(session -> {
                    session.end(now);
                    sessionRecorder.stop(session.getId());
                });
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
