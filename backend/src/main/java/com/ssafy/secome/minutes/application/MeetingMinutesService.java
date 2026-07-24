package com.ssafy.secome.minutes.application;

import com.ssafy.secome.meeting.application.MeetingParticipationReader;
import com.ssafy.secome.meeting.application.NotMeetingParticipantException;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.minutes.domain.MeetingMinutes;
import com.ssafy.secome.minutes.domain.MeetingMinutesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MeetingMinutesService {

    private final MeetingMinutesRepository meetingMinutesRepository;
    private final MeetingParticipationReader meetingParticipationReader;

    // 조회는 회의 참가 여부와 무관하게, 그 회의가 속한 프로젝트의 멤버면 허용한다
    @Transactional(readOnly = true)
    public MeetingMinutesResult getMinutes(Long meetingId, Long requesterId) {
        requireProjectMember(meetingId, requesterId);

        MeetingMinutes minutes = meetingMinutesRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new MeetingMinutesNotFoundException(meetingId));
        return MeetingMinutesResult.from(minutes);
    }

    @Transactional
    public MeetingMinutesResult updateMinutes(UpdateMeetingMinutesCommand command) {
        requireParticipant(command.meetingId(), command.requesterId());

        MeetingMinutes minutes = meetingMinutesRepository.findByMeetingId(command.meetingId())
                .orElseThrow(() -> new MeetingMinutesNotFoundException(command.meetingId()));

        minutes.update(command.title(), command.content());
        return MeetingMinutesResult.from(minutes);
    }

    private void requireParticipant(Long meetingId, Long requesterId) {
        if (!meetingParticipationReader.isParticipant(meetingId, requesterId)) {
            throw new NotMeetingParticipantException(requesterId);
        }
    }

    private void requireProjectMember(Long meetingId, Long requesterId) {
        if (!meetingParticipationReader.isProjectMember(meetingId, requesterId)) {
            throw new NotProjectMemberException(requesterId);
        }
    }
}
