package com.ssafy.secome.meeting.application;

import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import java.util.Comparator;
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

        // 종료·취소된 회의는 목록에 담지 않는다. "무엇이 종료·취소인가" 는 Meeting 이 알고 있으므로
        // 조건을 여기서 다시 쓰지 않고 도메인 판정을 그대로 쓴다.
        // 필터가 조립보다 앞에 있어야 참가자·세션 조회도 같이 줄어든다.
        return toSummaries(meetingRepository.findByProjectId(projectId).stream()
                .filter(meeting -> !meeting.isEnded() && !meeting.isCanceled())
                .toList());
    }

    /** 회의록 아카이브용 종료 회의 목록. 최근에 끝난 것부터. (취소는 endedAt 이 없어 자연히 빠진다) */
    @Transactional(readOnly = true)
    public List<MeetingSummary> listEnded(Long projectId, Long requesterId) {
        requireProjectMember(projectId, requesterId);

        return toSummaries(meetingRepository.findByProjectId(projectId).stream()
                .filter(Meeting::isEnded)
                .sorted(Comparator.comparing(Meeting::getEndedAt).reversed())
                .toList());
    }

    private List<MeetingSummary> toSummaries(List<Meeting> meetings) {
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
