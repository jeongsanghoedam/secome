package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingNotModifiableException;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SessionServiceTest {

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private MeetingRepository meetingRepository;

    @InjectMocks
    private SessionService sessionService;

    private static final Instant START_AT = Instant.parse("2026-07-21T00:00:00Z");

    private SetSessionsCommand.Item item(String topic) {
        return new SetSessionsCommand.Item(topic, 20, List.of("목표"));
    }

    private void givenMeeting() {
        given(meetingRepository.findById(10L))
                .willReturn(Optional.of(Meeting.create(1L, "회의", START_AT, START_AT)));
    }

    @Test
    @DisplayName("참가자가 교체하면 기존 세션을 삭제하고 새로 저장한다")
    void 교체_저장() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));
        given(sessionRepository.saveAll(any()))
                .willReturn(List.of(Session.create(10L, "주제A", 20, List.of("목표"))));
        givenMeeting();

        SessionPlanResult plan = sessionService.replace(
                new SetSessionsCommand(10L, 1L, List.of(item("주제A"))));

        verify(sessionRepository).deleteByMeetingId(10L);
        assertThat(plan.sessions()).extracting(SessionResult::topic).containsExactly("주제A");
        assertThat(plan.startAt()).isEqualTo(START_AT);
        assertThat(plan.endAt()).isEqualTo(START_AT.plusSeconds(20 * 60));
    }

    @Test
    @DisplayName("취소된 회의의 세션은 교체할 수 없다")
    void 교체_취소된_회의() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));
        Meeting canceled = Meeting.create(1L, "회의", START_AT, START_AT);
        canceled.cancel(START_AT);
        given(meetingRepository.findById(10L)).willReturn(Optional.of(canceled));

        assertThatThrownBy(() -> sessionService.replace(
                new SetSessionsCommand(10L, 1L, List.of(item("주제A"))))
        ).isInstanceOf(MeetingNotModifiableException.class);

        verify(sessionRepository, never()).deleteByMeetingId(any());
    }

    @Test
    @DisplayName("종료된 회의의 세션은 교체할 수 없다")
    void 교체_종료된_회의() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));
        Meeting ended = Meeting.create(1L, "회의", START_AT, START_AT);
        ended.beginEnding(START_AT);
        ended.end(START_AT);
        given(meetingRepository.findById(10L)).willReturn(Optional.of(ended));

        assertThatThrownBy(() -> sessionService.replace(
                new SetSessionsCommand(10L, 1L, List.of(item("주제A"))))
        ).isInstanceOf(MeetingNotModifiableException.class);

        verify(sessionRepository, never()).deleteByMeetingId(any());
    }

    @Test
    @DisplayName("회의가 존재하지 않으면 교체 시 NotFoundException")
    void 교체_회의없음() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));
        given(meetingRepository.findById(10L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> sessionService.replace(
                new SetSessionsCommand(10L, 1L, List.of(item("주제A"))))
        ).isInstanceOf(NotFoundException.class);

        verify(sessionRepository, never()).deleteByMeetingId(any());
    }

    @Test
    @DisplayName("참가자가 아니면 교체 시 예외")
    void 교체_권한없음() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));

        assertThatThrownBy(() -> sessionService.replace(
                new SetSessionsCommand(10L, 99L, List.of(item("주제A"))))
        ).isInstanceOf(NotMeetingParticipantException.class);
    }

    @Test
    @DisplayName("참가자가 조회하면 회의별 세션을 반환한다")
    void 조회() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.participant(10L, 1L)));
        given(sessionRepository.findByMeetingIdOrderById(10L))
                .willReturn(List.of(Session.create(10L, "주제A", 20, List.of("목표"))));
        givenMeeting();

        SessionPlanResult plan = sessionService.getSessions(10L, 1L);

        assertThat(plan.sessions()).extracting(SessionResult::topic).containsExactly("주제A");
        assertThat(plan.sessions()).extracting(SessionResult::status).containsExactly("NOT_STARTED");
        assertThat(plan.endAt()).isEqualTo(START_AT.plusSeconds(20 * 60));
    }

    @Test
    @DisplayName("회의가 존재하지 않으면 조회 시 NotFoundException")
    void 조회_회의없음() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.participant(10L, 1L)));
        given(meetingRepository.findById(10L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> sessionService.getSessions(10L, 1L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("참가자가 아니면 조회 시 예외")
    void 조회_권한없음() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));

        assertThatThrownBy(() -> sessionService.getSessions(10L, 99L))
                .isInstanceOf(NotMeetingParticipantException.class);
    }
}
