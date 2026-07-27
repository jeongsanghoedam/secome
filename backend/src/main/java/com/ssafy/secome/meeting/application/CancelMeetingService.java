package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CancelMeetingService {

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;

    public MeetingCancelResult cancel(Long meetingId, Long memberId) {
        Meeting meeting = findMeeting(meetingId);
        requireHost(meetingId, memberId);
        return cancelAndSave(meeting);
    }

    private Meeting findMeeting(Long meetingId) {
        return meetingRepository.findById(meetingId).orElseThrow(MeetingNotFoundException::new);
    }

    private void requireHost(Long meetingId, Long memberId) {
        MeetingParticipant caller = meetingParticipantRepository.findByMeetingId(meetingId).stream()
                .filter(p -> p.getMemberId().equals(memberId))
                .findFirst()
                .orElseThrow(NotHostException::new);

        if (caller.getRole() != ParticipantRole.HOST) {
            throw new NotHostException();
        }
    }

    private MeetingCancelResult cancelAndSave(Meeting meeting) {
        Long meetingId = meeting.getId();
        meeting.cancel(Instant.now());
        try {
            meeting = meetingRepository.save(meeting);
        } catch (ObjectOptimisticLockingFailureException e) {
            return resolveSaveConflict(meetingId, e);
        }
        return new MeetingCancelResult(meetingId, meeting.getCanceledAt());
    }

    private MeetingCancelResult resolveSaveConflict(Long meetingId, ObjectOptimisticLockingFailureException e) {
        Meeting confirmed = findMeeting(meetingId);
        if (!confirmed.isCanceled()) {
            throw e;
        }
        return new MeetingCancelResult(meetingId, confirmed.getCanceledAt());
    }
}
