package com.ssafy.secome.minutes.application;

import com.ssafy.secome.meeting.application.MeetingParticipationReader;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.minutes.domain.MeetingMinutes;
import com.ssafy.secome.minutes.domain.MeetingMinutesRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MeetingMinutesService {

    private final MeetingMinutesRepository meetingMinutesRepository;
    private final MeetingParticipationReader meetingParticipationReader;

    // 조회/수정 둘 다 회의 참가 여부와 무관하게, 그 회의가 속한 프로젝트의 멤버면 허용한다
    @Transactional(readOnly = true)
    public MeetingMinutesResult getMinutes(Long meetingId, Long requesterId) {
        requireProjectMember(meetingId, requesterId);

        MeetingMinutes minutes = meetingMinutesRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new MeetingMinutesNotFoundException(meetingId));
        return MeetingMinutesResult.from(minutes);
    }

    @Transactional
    public MeetingMinutesResult updateMinutes(UpdateMeetingMinutesCommand command) {
        requireProjectMember(command.meetingId(), command.requesterId());

        MeetingMinutes minutes = meetingMinutesRepository.findByMeetingId(command.meetingId())
                .orElseThrow(() -> new MeetingMinutesNotFoundException(command.meetingId()));

        minutes.update(command.title(), command.content());
        try {
            meetingMinutesRepository.saveAndFlush(minutes);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new MeetingMinutesConflictException(command.meetingId());
        }
        return MeetingMinutesResult.from(minutes);
    }

    /**
     * 회의록을 휴지통으로 보낸다. 행은 남고 deleted_at 만 찍히므로 복구로 되살릴 수 있다.
     * 편집과 삭제가 겹치면 늦은 쪽이 MINUTES_002 를 받는다 — updateMinutes 와 같은 처리다.
     */
    @Transactional
    public void deleteMinutes(Long meetingId, Long requesterId) {
        requireProjectMember(meetingId, requesterId);

        MeetingMinutes minutes = meetingMinutesRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new MeetingMinutesNotFoundException(meetingId));

        minutes.delete(Instant.now());
        try {
            meetingMinutesRepository.saveAndFlush(minutes);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new MeetingMinutesConflictException(meetingId);
        }
    }

    /**
     * 휴지통의 회의록을 되살린다. 회의록은 살았든 지워졌든 회의당 최대 1개라 대상이 항상 명확하다.
     * 복구 후 다시 읽어 본문을 돌려준다 — 프론트가 재조회 없이 바로 그린다.
     */
    @Transactional
    public MeetingMinutesResult restoreMinutes(Long meetingId, Long requesterId) {
        requireProjectMember(meetingId, requesterId);

        if (meetingMinutesRepository.restoreByMeetingId(meetingId) == 0) {
            throw new MeetingMinutesNotFoundException(meetingId);
        }
        MeetingMinutes minutes = meetingMinutesRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new MeetingMinutesNotFoundException(meetingId));
        return MeetingMinutesResult.from(minutes);
    }

    private void requireProjectMember(Long meetingId, Long requesterId) {
        if (!meetingParticipationReader.isProjectMember(meetingId, requesterId)) {
            throw new NotProjectMemberException(requesterId);
        }
    }
}
