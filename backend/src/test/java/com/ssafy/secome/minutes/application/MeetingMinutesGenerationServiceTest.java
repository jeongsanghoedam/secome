package com.ssafy.secome.minutes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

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
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class MeetingMinutesGenerationServiceTest {

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingMinutesRepository meetingMinutesRepository;

    @Mock
    private MeetingParticipationReader meetingParticipationReader;

    @Mock
    private MeetingSummaryService meetingSummaryService;

    @Mock
    private MeetingTranscriptReader meetingTranscriptReader;

    @InjectMocks
    private MeetingMinutesGenerationService meetingMinutesGenerationService;

    private Meeting meeting() {
        return Meeting.create(1L, "킥오프", Instant.now().plusSeconds(3600), Instant.now());
    }

    private List<TranscribedUtterance> utterances() {
        return List.of(new TranscribedUtterance(0.0, 4.24, "오늘은 로그인 방식을 정하겠습니다."));
    }

    @Test
    @DisplayName("정상 흐름이면 저장된 발화를 모아 AI 요약을 받아 회의록을 생성한다")
    void 생성_성공() {
        List<TranscribedUtterance> utterances = utterances();
        given(meetingParticipationReader.isProjectMember(1L, 10L)).willReturn(true);
        given(meetingMinutesRepository.findDeletedFlagByMeetingId(1L)).willReturn(Optional.empty());
        given(meetingRepository.findById(1L)).willReturn(Optional.of(meeting()));
        given(meetingTranscriptReader.readByMeetingId(1L)).willReturn(utterances);
        given(meetingSummaryService.generateFinalSummary(any(), any())).willReturn("# 최종 회의록\n내용");

        MeetingMinutesResult result = meetingMinutesGenerationService.generate(1L, 10L);

        assertThat(result.meetingId()).isEqualTo(1L);
        assertThat(result.title()).isEqualTo("킥오프");
        assertThat(result.content()).isEqualTo("# 최종 회의록\n내용");
        // 회의 제목은 회의록 제목으로만 쓰고 AI에는 보내지 않는다 — 넘기는 건 발화와,
        // 한도를 세는 데만 쓰는 요청자뿐이다.
        verify(meetingSummaryService).generateFinalSummary(utterances, 10L);
        verify(meetingMinutesRepository).save(any(MeetingMinutes.class));
    }

    @Test
    @DisplayName("변환된 발화가 하나도 없으면 MeetingTranscriptEmptyException, AI 호출은 안 한다")
    void 대화기록_없음() {
        given(meetingParticipationReader.isProjectMember(1L, 10L)).willReturn(true);
        given(meetingMinutesRepository.findDeletedFlagByMeetingId(1L)).willReturn(Optional.empty());
        given(meetingRepository.findById(1L)).willReturn(Optional.of(meeting()));
        given(meetingTranscriptReader.readByMeetingId(1L)).willReturn(List.of());

        assertThatThrownBy(() -> meetingMinutesGenerationService.generate(1L, 10L))
                .isInstanceOf(MeetingTranscriptEmptyException.class);

        verify(meetingSummaryService, never()).generateFinalSummary(any(), any());
        verify(meetingMinutesRepository, never()).save(any());
    }

    @Test
    @DisplayName("지워진 회의록이 있으면 MeetingMinutesDeletedException — AI 를 부르기 전에 끊는다")
    void 삭제된_회의록_존재() {
        given(meetingParticipationReader.isProjectMember(1L, 10L)).willReturn(true);
        given(meetingMinutesRepository.findDeletedFlagByMeetingId(1L)).willReturn(Optional.of(true));

        assertThatThrownBy(() -> meetingMinutesGenerationService.generate(1L, 10L))
                .isInstanceOf(MeetingMinutesDeletedException.class);

        // 재생성해도 같은 발화에 같은 프롬프트라 결과가 같다 — gpt-5 토큰을 태우지 않는 것이 핵심
        verify(meetingSummaryService, never()).generateFinalSummary(any(), any());
        verify(meetingMinutesRepository, never()).save(any());
    }

    @Test
    @DisplayName("이미 회의록이 있으면 MeetingMinutesAlreadyExistsException, AI 호출은 안 한다")
    void 이미_존재() {
        given(meetingParticipationReader.isProjectMember(1L, 10L)).willReturn(true);
        given(meetingMinutesRepository.findDeletedFlagByMeetingId(1L)).willReturn(Optional.of(false));

        assertThatThrownBy(() -> meetingMinutesGenerationService.generate(1L, 10L))
                .isInstanceOf(MeetingMinutesAlreadyExistsException.class);

        verify(meetingSummaryService, never()).generateFinalSummary(any(), any());
    }

    @Test
    @DisplayName("존재 확인 통과 후 동시 요청으로 먼저 저장되면 500 대신 MeetingMinutesAlreadyExistsException")
    void 동시_생성_경합() {
        given(meetingParticipationReader.isProjectMember(1L, 10L)).willReturn(true);
        given(meetingMinutesRepository.findDeletedFlagByMeetingId(1L)).willReturn(Optional.empty());
        given(meetingRepository.findById(1L)).willReturn(Optional.of(meeting()));
        given(meetingTranscriptReader.readByMeetingId(1L)).willReturn(utterances());
        given(meetingSummaryService.generateFinalSummary(any(), any())).willReturn("# 최종 회의록\n내용");
        given(meetingMinutesRepository.save(any(MeetingMinutes.class)))
                .willThrow(new DataIntegrityViolationException("uk_meeting_minutes_meeting_id"));

        assertThatThrownBy(() -> meetingMinutesGenerationService.generate(1L, 10L))
                .isInstanceOf(MeetingMinutesAlreadyExistsException.class);
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 NotProjectMemberException")
    void 멤버_아님() {
        given(meetingParticipationReader.isProjectMember(1L, 99L)).willReturn(false);

        assertThatThrownBy(() -> meetingMinutesGenerationService.generate(1L, 99L))
                .isInstanceOf(NotProjectMemberException.class);

        verify(meetingMinutesRepository, never()).findDeletedFlagByMeetingId(any());
    }

    @Test
    @DisplayName("존재하지 않는 회의면 MeetingNotFoundException")
    void 회의_없음() {
        given(meetingParticipationReader.isProjectMember(1L, 10L)).willReturn(true);
        given(meetingMinutesRepository.findDeletedFlagByMeetingId(1L)).willReturn(Optional.empty());
        given(meetingRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> meetingMinutesGenerationService.generate(1L, 10L))
                .isInstanceOf(MeetingNotFoundException.class);

        verify(meetingSummaryService, never()).generateFinalSummary(any(), any());
    }
}
