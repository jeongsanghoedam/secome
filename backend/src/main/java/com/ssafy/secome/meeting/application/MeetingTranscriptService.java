package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.MeetingTranscriptStatus;
import com.ssafy.secome.meeting.domain.MeetingUtterance;
import com.ssafy.secome.meeting.domain.SessionRepository;
import com.ssafy.secome.meeting.domain.SessionUtterance;
import com.ssafy.secome.meeting.domain.SessionUtteranceRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingTranscriptService {

    public static final int MAX_PAGE_SIZE = 500;

    private final MeetingRepository meetingRepository;
    private final SessionRepository sessionRepository;
    private final SessionUtteranceRepository sessionUtteranceRepository;
    private final MeetingParticipationReader meetingParticipationReader;

    /**
     * 회의에서 오간 대화를 발언 단위로 한 페이지 준다. {@code agendaItemId} 를 주면 그 안건 구간만.
     *
     * <p>{@code size + 1} 건을 읽어 다음 페이지가 있는지 본다. 따로 세면 그 사이 재변환이 끼어들
     * 때 개수와 내용이 어긋난다.
     */
    public MeetingTranscriptResult read(Long meetingId, Long requesterId, Long agendaItemId, Long cursor, int size) {
        requireProjectMember(meetingId, requesterId);
        requireSessionOf(meetingId, agendaItemId);

        int pageSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        List<MeetingUtterance> found = sessionUtteranceRepository.findPageByMeetingId(
                meetingId, agendaItemId, spokenAtOf(cursor), cursor, PageRequest.of(0, pageSize + 1));

        boolean hasNext = found.size() > pageSize;
        List<MeetingUtterance> utterances = List.copyOf(hasNext ? found.subList(0, pageSize) : found);
        return new MeetingTranscriptResult(
                MeetingTranscriptStatus.of(sessionRepository.findTranscriptProgressByMeetingId(meetingId)),
                utterances,
                hasNext ? utterances.getLast().id() : null,
                hasNext);
    }

    // 회의에 참가했는지는 묻지 않는다. 못 들어간 회의의 대화도 팀원이면 읽을 수 있어야 한다
    // (회의록 조회와 같은 규칙 — MeetingMinutesService).
    private void requireProjectMember(Long meetingId, Long requesterId) {
        if (meetingParticipationReader.isProjectMember(meetingId, requesterId)) {
            return;
        }
        // 없는 회의와 남의 회의를 구분해 알린다. 존재 조회는 멤버가 아닐 때만 한다.
        if (!meetingRepository.existsById(meetingId)) {
            throw new MeetingNotFoundException();
        }
        throw new NotProjectMemberException(requesterId);
    }

    private void requireSessionOf(Long meetingId, Long agendaItemId) {
        if (agendaItemId == null) {
            return;
        }
        if (!sessionRepository.existsByIdAndMeetingId(agendaItemId, meetingId)) {
            throw new SessionNotInMeetingException(agendaItemId, meetingId);
        }
    }

    /**
     * 커서가 가리키는 발화의 시각. 커서를 ID 하나로 받지만 자르는 기준은 (시각, ID) 라서
     * 시각을 한 번 더 읽어야 한다 — 이유는 {@link SessionUtteranceRepository#findPageByMeetingId}.
     */
    private Instant spokenAtOf(Long cursor) {
        if (cursor == null) {
            return null;
        }
        return sessionUtteranceRepository.findById(cursor)
                .map(SessionUtterance::getSpokenAt)
                .orElseThrow(() -> new TranscriptCursorNotFoundException(cursor));
    }
}
