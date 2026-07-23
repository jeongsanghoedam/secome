package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MeetingParticipationReader {

    private final MeetingParticipantRepository meetingParticipantRepository;

    public boolean isParticipant(Long meetingId, Long memberId) {
        return meetingParticipantRepository.existsByMeetingIdAndMemberId(meetingId, memberId);
    }
}
