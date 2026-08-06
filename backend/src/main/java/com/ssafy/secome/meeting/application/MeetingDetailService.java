package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.project.application.ProjectMembershipReader;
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
    private final ProjectMembershipReader projectMembershipReader;
    private final MemberReader memberReader;

    @Transactional(readOnly = true)
    public MeetingDetailResult getDetail(Long meetingId, Long requesterId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(MeetingNotFoundException::new);
        requireProjectMember(meeting, requesterId);

        List<MeetingParticipant> participants = meetingParticipantRepository.findByMeetingId(meetingId);

        Map<Long, MemberProfile> profiles = memberReader.profilesOf(
                participants.stream().map(MeetingParticipant::getMemberId).collect(Collectors.toSet()));

        return MeetingDetailResult.of(meeting, participants, profiles);
    }

    // 초대받았는지는 묻지 않는다. 초대받지 못한 회의도 팀원이면 무엇을 하는 자리인지 볼 수 있어야
    // 한다 (회의록·대화 로그 조회와 같은 규칙 — MeetingMinutesService, MeetingTranscriptService).
    // 조회만 열리는 것이고, 입장은 여전히 초대받은 사람만 — MeetingJoinService 가 막는다.
    private void requireProjectMember(Meeting meeting, Long requesterId) {
        if (!projectMembershipReader.isMember(meeting.getProjectId(), requesterId)) {
            throw new NotProjectMemberException(requesterId);
        }
    }
}
