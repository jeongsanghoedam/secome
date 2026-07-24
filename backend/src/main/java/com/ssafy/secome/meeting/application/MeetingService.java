package com.ssafy.secome.meeting.application;

import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MeetingService {

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final SessionRepository sessionRepository;
    private final MemberReader memberReader;
    private final ProjectMembershipReader projectMembershipReader;

    @Transactional(readOnly = true)
    public List<MeetingSummary> list(Long projectId, Long requesterId) {
        requireProjectMember(projectId, requesterId);

        List<Meeting> meetings = meetingRepository.findByProjectId(projectId);
        if (meetings.isEmpty()) {
            return List.of();
        }

        List<Long> meetingIds = meetings.stream().map(Meeting::getId).toList();
        List<MeetingParticipant> participants = meetingParticipantRepository.findByMeetingIdIn(meetingIds);
        List<Session> sessions = sessionRepository.findByMeetingIdIn(meetingIds);

        Map<Long, List<MeetingParticipant>> participantsByMeeting =
                participants.stream().collect(Collectors.groupingBy(MeetingParticipant::getMeetingId));
        Map<Long, List<Session>> sessionsByMeeting =
                sessions.stream().collect(Collectors.groupingBy(Session::getMeetingId));

        Set<Long> hostIds = participants.stream()
                .filter(participant -> participant.getRole() == ParticipantRole.HOST)
                .map(MeetingParticipant::getMemberId)
                .collect(Collectors.toSet());
        Map<Long, String> hostNames = memberReader.namesOf(hostIds);

        return meetings.stream()
                .map(meeting -> MeetingSummary.of(
                        meeting,
                        sessionsByMeeting.getOrDefault(meeting.getId(), List.of()),
                        participantsByMeeting.getOrDefault(meeting.getId(), List.of()),
                        hostNames))
                .toList();
    }

    private void requireProjectMember(Long projectId, Long requesterId) {
        if (!projectMembershipReader.isMember(projectId, requesterId)) {
            throw new NotProjectMemberException(requesterId);
        }
    }
}
