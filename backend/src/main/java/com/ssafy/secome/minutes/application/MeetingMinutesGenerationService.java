package com.ssafy.secome.minutes.application;

import com.ssafy.secome.ai.application.MeetingSummaryService;
import com.ssafy.secome.meeting.application.MeetingNotFoundException;
import com.ssafy.secome.meeting.application.MeetingParticipationReader;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.minutes.domain.MeetingMinutes;
import com.ssafy.secome.minutes.domain.MeetingMinutesRepository;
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

    // STT 결과(transcripts)를 받아 AI로 최종 회의록을 만들고 처음 저장한다. 이후 수정은
    // MeetingMinutesService.updateMinutes()로. AI 호출은 최대 3분 걸릴 수 있어
    // 트랜잭션을 걸지 않는다(ai/docs/API.md 6.2) — 저장은 repository.save() 한 번뿐이라
    // Spring Data JPA가 그 호출 자체를 알아서 트랜잭션으로 감싼다.
    public MeetingMinutesResult generate(GenerateMeetingMinutesCommand command) {
        requireProjectMember(command.meetingId(), command.requesterId());
        requireNoExistingMinutes(command.meetingId());
        Meeting meeting = meetingRepository.findById(command.meetingId())
                .orElseThrow(MeetingNotFoundException::new);

        String content = meetingSummaryService.generateFinalSummary(meeting.getTitle(), command.transcripts());

        MeetingMinutes minutes = MeetingMinutes.create(
                command.meetingId(), meeting.getTitle(), content, command.requesterId());
        // 위 존재 확인과 여기 사이(AI 호출 구간)에 동시 요청이 끼어들면 둘 다 통과해서
        // save()가 유니크 제약(uk_meeting_minutes_meeting_id)에 걸릴 수 있다. 그 경우
        // DataIntegrityViolationException을 그대로 흘리면 500이 나가므로, 의도한
        // 409(MINUTES_003)로 통일한다.
        try {
            meetingMinutesRepository.save(minutes);
        } catch (DataIntegrityViolationException e) {
            throw new MeetingMinutesAlreadyExistsException(command.meetingId());
        }
        return MeetingMinutesResult.from(minutes);
    }

    private void requireProjectMember(Long meetingId, Long requesterId) {
        if (!meetingParticipationReader.isProjectMember(meetingId, requesterId)) {
            throw new NotProjectMemberException(requesterId);
        }
    }

    private void requireNoExistingMinutes(Long meetingId) {
        if (meetingMinutesRepository.findByMeetingId(meetingId).isPresent()) {
            throw new MeetingMinutesAlreadyExistsException(meetingId);
        }
    }
}
