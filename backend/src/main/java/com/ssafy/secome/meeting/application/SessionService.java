package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final SessionRepository sessionRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;

    @Transactional
    public List<SessionView> replace(SetSessionsCommand command) {
        requireParticipant(command.meetingId(), command.requesterId());

        sessionRepository.deleteByMeetingId(command.meetingId());

        List<Session> sessions = command.sessions().stream()
                .map(item -> Session.create(
                        command.meetingId(), item.topic(), item.durationMinutes(), item.goals()))
                .toList();

        return sessionRepository.saveAll(sessions).stream()
                .map(SessionView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SessionView> getSessions(Long meetingId, Long requesterId) {
        requireParticipant(meetingId, requesterId);

        return sessionRepository.findByMeetingId(meetingId).stream()
                .map(SessionView::from)
                .toList();
    }

    private void requireParticipant(Long meetingId, Long requesterId) {
        boolean participant = meetingParticipantRepository.findByMeetingId(meetingId).stream()
                .map(MeetingParticipant::getMemberId)
                .anyMatch(requesterId::equals);
        if (!participant) {
            throw new NotMeetingParticipantException(requesterId);
        }
    }
}
