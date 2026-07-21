package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import java.util.ArrayList;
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
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final TeamMembershipReader teamMembershipReader;

    @Transactional
    public CreatedMeeting create(CreateMeetingCommand command) {
        Set<Long> participantIds = removeHost(command.teamId(), command.hostId(), command.participantMemberIds());

        Meeting meeting = meetingRepository.save(
                Meeting.create(command.teamId(), command.title(), command.startAt()));

        List<MeetingParticipant> participants = new ArrayList<>();
        participants.add(MeetingParticipant.host(meeting.getId(), command.hostId()));
        participantIds.forEach(id -> participants.add(MeetingParticipant.participant(meeting.getId(), id)));

        List<CreatedMeeting.Participant> participantViews = meetingParticipantRepository.saveAll(participants).stream()
                .map(participant -> new CreatedMeeting.Participant(participant.getMemberId(), participant.getRole()))
                .toList();

        return new CreatedMeeting(
                meeting.getId(), meeting.getTeamId(), meeting.getTitle(), meeting.getStartAt(), participantViews);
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
