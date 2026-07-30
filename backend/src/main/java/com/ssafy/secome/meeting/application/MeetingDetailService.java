package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MeetingDetailService {

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final MemberReader memberReader;

    @Transactional(readOnly = true)
    public MeetingDetailResult getDetail(Long meetingId, Long requesterId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(MeetingNotFoundException::new);

        List<MeetingParticipant> participants = meetingParticipantRepository.findByMeetingId(meetingId);
        requireParticipant(participants, requesterId);

        Map<Long, MemberProfile> profiles = memberReader.profilesOf(
                participants.stream().map(MeetingParticipant::getMemberId).collect(Collectors.toSet()));

        return MeetingDetailResult.of(meeting, participants, profiles);
    }

    private void requireParticipant(List<MeetingParticipant> participants, Long requesterId) {
        boolean participant = participants.stream()
                .map(MeetingParticipant::getMemberId)
                .anyMatch(requesterId::equals);
        if (!participant) {
            throw new NotMeetingParticipantException(requesterId);
        }
    }
}
