package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingNotModifiableException;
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

        Meeting meeting = findMeeting(command.meetingId());
        if (!meeting.isModifiable()) {
            throw new MeetingNotModifiableException();
        }

        sessionRepository.deleteByMeetingId(command.meetingId());

        List<Session> sessions = command.sessions().stream()
                .map(item -> Session.create(
                        command.meetingId(), item.topic(), item.durationMinutes(), item.goals()))
                .toList();

        List<Session> saved = sessionRepository.saveAll(sessions);
        return SessionPlanResult.of(meeting.getStartAt(), saved);
    }

    @Transactional(readOnly = true)
    public SessionPlanResult getSessions(Long meetingId, Long requesterId) {
        requireParticipant(meetingId, requesterId);

        List<Session> sessions = sessionRepository.findByMeetingIdOrderById(meetingId);
        return SessionPlanResult.of(findMeeting(meetingId).getStartAt(), sessions);
    }

    // 회의 중간 입장자용. 계획 전체가 아니라 "지금 어디까지 왔는지"만 본다.
    @Transactional(readOnly = true)
    public SessionProgressResult getProgress(Long meetingId, Long requesterId) {
        requireParticipant(meetingId, requesterId);

        return SessionProgressResult.of(
                sessionRepository.findByMeetingIdOrderById(meetingId), Instant.now());
    }

    private Meeting findMeeting(Long meetingId) {
        return meetingRepository.findById(meetingId)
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
