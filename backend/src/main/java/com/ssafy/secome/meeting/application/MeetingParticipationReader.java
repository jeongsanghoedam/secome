package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MeetingParticipationReader {

    private final MeetingParticipantRepository meetingParticipantRepository;
    private final MeetingRepository meetingRepository;
    private final ProjectMembershipReader projectMembershipReader;

    public boolean isParticipant(Long meetingId, Long memberId) {
        return meetingParticipantRepository.existsByMeetingIdAndMemberId(meetingId, memberId);
    }

    // 회의에 참가하지 않았어도, 그 회의가 속한 프로젝트의 멤버인지 확인 (조회 권한용)
    public boolean isProjectMember(Long meetingId, Long memberId) {
        return meetingRepository.findById(meetingId)
                .map(meeting -> projectMembershipReader.isMember(meeting.getProjectId(), memberId))
                .orElse(false);
    }
}
