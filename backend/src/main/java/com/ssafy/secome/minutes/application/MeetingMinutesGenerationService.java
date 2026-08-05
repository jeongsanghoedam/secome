package com.ssafy.secome.minutes.application;

import com.ssafy.secome.ai.application.MeetingSummaryService;
import com.ssafy.secome.ai.application.TranscribedUtterance;
import com.ssafy.secome.meeting.application.MeetingNotFoundException;
import com.ssafy.secome.meeting.application.MeetingParticipationReader;
import com.ssafy.secome.meeting.application.MeetingTranscriptReader;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.minutes.domain.MeetingMinutes;
import com.ssafy.secome.minutes.domain.MeetingMinutesRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MeetingMinutesGenerationService {

    private final MeetingRepository meetingRepository;
    private final MeetingMinutesRepository meetingMinutesRepository;
    private final MeetingParticipationReader meetingParticipationReader;
    private final MeetingSummaryService meetingSummaryService;
    private final MeetingTranscriptReader meetingTranscriptReader;

    // 세션별로 이미 저장된 STT를 모아 AI로 최종 회의록을 만들고 처음 저장한다. 호출자는
    // 대화 로그를 몰라도 된다 — meetingId만 준다. 이후 수정은
    // MeetingMinutesService.updateMinutes()로. AI 호출은 최대 3분 걸릴 수 있어
    // 트랜잭션을 걸지 않는다(ai/docs/API.md 6.2) — 저장은 repository.save() 한 번뿐이라
    // Spring Data JPA가 그 호출 자체를 알아서 트랜잭션으로 감싼다.
    public MeetingMinutesResult generate(Long meetingId, Long requesterId) {
        requireProjectMember(meetingId, requesterId);
        requireNoExistingMinutes(meetingId);
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(MeetingNotFoundException::new);

        List<TranscribedUtterance> utterances = meetingTranscriptReader.readByMeetingId(meetingId);
        // AI 서버는 발화가 비면 422라 여기서 먼저 막는다 — 원인이 응답에 드러나고, 어차피
        // 실패할 호출에 gpt-5 토큰을 쓰지 않는다. 변환이 아직이면 잠시 후 다시 부르면 된다.
        if (utterances.isEmpty()) {
            throw new MeetingTranscriptEmptyException(meetingId);
        }
        String content = meetingSummaryService.generateFinalSummary(utterances, requesterId);

        MeetingMinutes minutes = MeetingMinutes.create(
                meetingId, meeting.getTitle(), content, requesterId);
        // 위 존재 확인과 여기 사이(AI 호출 구간)에 동시 요청이 끼어들면 둘 다 통과해서
        // save()가 유니크 제약(uk_meeting_minutes_meeting_id)에 걸릴 수 있다. 그 경우
        // DataIntegrityViolationException을 그대로 흘리면 500이 나가므로, 의도한
        // 409(MINUTES_003)로 통일한다.
        try {
            meetingMinutesRepository.save(minutes);
        } catch (DataIntegrityViolationException e) {
            throw new MeetingMinutesAlreadyExistsException(meetingId);
        }
        return MeetingMinutesResult.from(minutes);
    }

    private void requireProjectMember(Long meetingId, Long requesterId) {
        if (!meetingParticipationReader.isProjectMember(meetingId, requesterId)) {
            throw new NotProjectMemberException(requesterId);
        }
    }

    // 지워진 회의록까지 본다(네이티브) — findByMeetingId 는 필터에 걸려 못 보고, 그러면
    // AI 호출 3분을 마친 뒤에야 유니크 제약에 걸린다. gpt-5 토큰을 쓰기 전에 끊는다.
    private void requireNoExistingMinutes(Long meetingId) {
        meetingMinutesRepository.findDeletedFlagByMeetingId(meetingId).ifPresent(deleted -> {
            if (deleted) {
                throw new MeetingMinutesDeletedException(meetingId);
            }
            throw new MeetingMinutesAlreadyExistsException(meetingId);
        });
    }
}
