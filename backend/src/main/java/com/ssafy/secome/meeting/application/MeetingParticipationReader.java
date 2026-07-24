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

    // 멤버십 판단 자체는 project 도메인(ProjectMembershipReader)에 위임한다.
    // 여기서 하는 일은 meetingId → projectId 번역뿐 — 이 정보는 meeting만 갖고 있다.
    public boolean isProjectMember(Long meetingId, Long memberId) {
        return meetingRepository.findById(meetingId)
                .map(meeting -> projectMembershipReader.isMember(meeting.getProjectId(), memberId))
                .orElse(false);
    }
}
