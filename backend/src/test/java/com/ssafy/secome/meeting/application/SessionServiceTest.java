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
import org.springframework.test.util.ReflectionTestUtils;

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

    private void givenParticipant() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.participant(10L, 1L)));
    }

    private Session session(Long id, String topic) {
        Session session = Session.create(10L, topic, 20, List.of("목표"));
        ReflectionTestUtils.setField(session, "id", id);
        return session;
    }

    private void givenSessions(Session... sessions) {
        given(sessionRepository.findByMeetingIdOrderById(10L)).willReturn(List.of(sessions));
    }

    @Test
    @DisplayName("진행 중인 세션이 있으면 현재 세션과 순번, 다음 세션을 함께 준다")
    void 진행상태_진행중() {
        Session first = session(1L, "주제A");
        Session second = session(2L, "주제B");
        first.start(Instant.now());
        givenParticipant();
        givenSessions(first, second);

        SessionProgressResult progress = sessionService.getProgress(10L, 1L);

        assertThat(progress.current().topic()).isEqualTo("주제A");
        assertThat(progress.currentOrder()).isEqualTo(1);
        assertThat(progress.next().topic()).isEqualTo("주제B");
        assertThat(progress.nextOrder()).isEqualTo(2);
        assertThat(progress.total()).isEqualTo(2);
        assertThat(progress.serverNow()).isNotNull();
    }

    @Test
    @DisplayName("세션 사이 공백이면 현재는 비고 다음 세션만 준다")
    void 진행상태_세션사이_공백() {
        Session first = session(1L, "주제A");
        Session second = session(2L, "주제B");
        first.start(Instant.now());
        first.end(Instant.now());
        givenParticipant();
        givenSessions(first, second);

        SessionProgressResult progress = sessionService.getProgress(10L, 1L);

        assertThat(progress.current()).isNull();
        assertThat(progress.currentOrder()).isNull();
        assertThat(progress.next().topic()).isEqualTo("주제B");
        assertThat(progress.total()).isEqualTo(2);
        // nextOrder 가 2 라는 것이 "첫 세션 시작 전"과 이 상태를 구분하는 유일한 근거다.
        assertThat(progress.nextOrder()).isEqualTo(2);
    }

    @Test
    @DisplayName("첫 세션 시작 전이면 첫 세션이 다음 세션으로 나온다")
    void 진행상태_시작_전() {
        givenParticipant();
        givenSessions(session(1L, "주제A"), session(2L, "주제B"));

        SessionProgressResult progress = sessionService.getProgress(10L, 1L);

        assertThat(progress.current()).isNull();
        assertThat(progress.next().topic()).isEqualTo("주제A");
        assertThat(progress.total()).isEqualTo(2);
        assertThat(progress.nextOrder()).isEqualTo(1);
    }

    @Test
    @DisplayName("마지막 세션이 진행 중이면 다음 세션은 비어 있다")
    void 진행상태_마지막_세션() {
        Session first = session(1L, "주제A");
        Session second = session(2L, "주제B");
        first.start(Instant.now());
        first.end(Instant.now());
        second.start(Instant.now());
        givenParticipant();
        givenSessions(first, second);

        SessionProgressResult progress = sessionService.getProgress(10L, 1L);

        assertThat(progress.current().topic()).isEqualTo("주제B");
        assertThat(progress.currentOrder()).isEqualTo(2);
        assertThat(progress.next()).isNull();
        assertThat(progress.nextOrder()).isNull();
    }

    @Test
    @DisplayName("계획된 세션이 없으면 total 0 으로 구분된다")
    void 진행상태_계획_없음() {
        givenParticipant();
        givenSessions();

        SessionProgressResult progress = sessionService.getProgress(10L, 1L);

        assertThat(progress.current()).isNull();
        assertThat(progress.next()).isNull();
        assertThat(progress.nextOrder()).isNull();
        assertThat(progress.total()).isZero();
    }

    @Test
    @DisplayName("모든 세션이 끝났으면 current·next 는 비고 total 만 남는다")
    void 진행상태_전부_종료() {
        Session only = session(1L, "주제A");
        only.start(Instant.now());
        only.end(Instant.now());
        givenParticipant();
        givenSessions(only);

        SessionProgressResult progress = sessionService.getProgress(10L, 1L);

        assertThat(progress.current()).isNull();
        assertThat(progress.next()).isNull();
        assertThat(progress.nextOrder()).isNull();
        assertThat(progress.total()).isEqualTo(1);
    }

    @Test
    @DisplayName("참가자가 아니면 진행 상태 조회 시 예외")
    void 진행상태_권한없음() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));

        assertThatThrownBy(() -> sessionService.getProgress(10L, 99L))
                .isInstanceOf(NotMeetingParticipantException.class);
    }
}
