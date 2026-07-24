package com.ssafy.secome.meeting.application;

import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import java.time.Instant;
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
    private final ProjectMembershipReader projectMembershipReader;

    @Transactional
    public CreatedMeeting create(CreateMeetingCommand command) {
        Set<Long> participantIds = removeHost(command.projectId(), command.hostId(), command.participantMemberIds());

        Meeting meeting = meetingRepository.save(
                Meeting.create(command.projectId(), command.title(), command.startAt(), Instant.now()));

        List<MeetingParticipant> participants = new ArrayList<>();
        participants.add(MeetingParticipant.host(meeting.getId(), command.hostId()));
        participantIds.forEach(id -> participants.add(MeetingParticipant.participant(meeting.getId(), id)));

        List<CreatedMeeting.Participant> participantViews = meetingParticipantRepository.saveAll(participants).stream()
                .map(participant -> new CreatedMeeting.Participant(participant.getMemberId(), participant.getRole()))
                .toList();

        return new CreatedMeeting(
                meeting.getId(), meeting.getProjectId(), meeting.getTitle(), meeting.getStartAt(), participantViews);
    }

    private Set<Long> removeHost(Long projectId, Long hostId, Set<Long> participantMemberIds) {
        requireProjectMember(projectId, hostId);

        Set<Long> participantIds = new LinkedHashSet<>(participantMemberIds);
        participantIds.remove(hostId);

        if (participantIds.isEmpty()) {
            throw new IllegalArgumentException("호스트 외 참가자가 최소 1명 필요합니다.");
        }
        participantIds.forEach(participantId -> requireProjectMember(projectId, participantId));

        return participantIds;
    }

    private void requireProjectMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(memberId);
        }
    }
}
