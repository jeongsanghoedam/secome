package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final SessionRepository sessionRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final MeetingRepository meetingRepository;

    @Transactional
    public SessionPlanResult replace(SetSessionsCommand command) {
        requireParticipant(command.meetingId(), command.requesterId());

        sessionRepository.deleteByMeetingId(command.meetingId());

        List<Session> sessions = command.sessions().stream()
                .map(item -> Session.create(
                        command.meetingId(), item.topic(), item.durationMinutes(), item.goals()))
                .toList();

        List<Session> saved = sessionRepository.saveAll(sessions);
        return SessionPlanResult.of(startAt(command.meetingId()), saved);
    }

    @Transactional(readOnly = true)
    public SessionPlanResult getSessions(Long meetingId, Long requesterId) {
        requireParticipant(meetingId, requesterId);

        List<Session> sessions = sessionRepository.findByMeetingIdOrderById(meetingId);
        return SessionPlanResult.of(startAt(meetingId), sessions);
    }

    private Instant startAt(Long meetingId) {
        return meetingRepository.findById(meetingId)
                .map(Meeting::getStartAt)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 회의입니다: " + meetingId));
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
