package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.Session;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CreateMeetingService {

    private final MeetingRepository meetingRepository;
    private final TeamMembershipReader teamMembershipReader;

    @Transactional
    public Meeting create(CreateMeetingCommand command) {
        Set<Long> participantIds = removeHost(command.teamId(), command.hostId(), command.participantMemberIds());
        List<Session> sessions = command.sessions().stream()
                .map(session -> Session.create(session.topic(), session.durationMinutes(), session.goals()))
                .toList();

        Meeting meeting = Meeting.create(command.teamId(), command.title(), command.startAt(), sessions);
        meeting.addHost(command.hostId());
        participantIds.forEach(meeting::addParticipant);

        return meetingRepository.save(meeting);
    }

    private Set<Long> removeHost(Long teamId, Long hostId, Set<Long> participantMemberIds) {
        requireTeamMember(teamId, hostId);

        Set<Long> participantIds = new LinkedHashSet<>(participantMemberIds);
        participantIds.remove(hostId);

        if (participantIds.isEmpty()) {
            throw new IllegalArgumentException("호스트 외 참가자가 최소 1명 필요합니다.");
        }
        participantIds.forEach(participantId -> requireTeamMember(teamId, participantId));

        return participantIds;
    }

    private void requireTeamMember(Long teamId, Long memberId) {
        if (!teamMembershipReader.isMember(teamId, memberId)) {
            throw new NotTeamMemberException(memberId);
        }
    }
}
