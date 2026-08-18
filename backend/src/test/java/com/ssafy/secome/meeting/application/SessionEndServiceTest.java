package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionNotModifiableException;
import com.ssafy.secome.meeting.domain.SessionRepository;
import com.ssafy.secome.meeting.domain.SessionStatus;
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
class SessionEndServiceTest {

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private SessionRecorder sessionRecorder;

    @InjectMocks
    private SessionEndService sessionEndService;

    private Session session(Long id) {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));
        ReflectionTestUtils.setField(session, "id", id);
        return session;
    }

    private void givenHost() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));
    }

    @Test
    @DisplayName("진행 중인 세션을 종료한다")
    void 종료() {
        Session target = session(1L);
        target.start(Instant.now());
        givenHost();
        given(sessionRepository.findById(1L)).willReturn(Optional.of(target));

        SessionResult result = sessionEndService.end(10L, 1L, 1L);

        assertThat(result.status()).isEqualTo("ENDED");
        assertThat(result.endedAt()).isNotNull();
    }

    @Test
    @DisplayName("세션을 종료하면 그 세션의 녹음도 끝낸다")
    void 종료하면_녹음도_끝냄() {
        Session target = session(1L);
        target.start(Instant.now());
        givenHost();
        given(sessionRepository.findById(1L)).willReturn(Optional.of(target));

        sessionEndService.end(10L, 1L, 1L);

        then(sessionRecorder).should().stop(1L);
    }

    @Test
    @DisplayName("아직 시작하지 않은 세션을 종료하면 SessionNotModifiableException")
    void 시작안한_세션_종료_예외() {
        Session target = session(1L);
        givenHost();
        given(sessionRepository.findById(1L)).willReturn(Optional.of(target));

        assertThatThrownBy(() -> sessionEndService.end(10L, 1L, 1L))
                .isInstanceOf(SessionNotModifiableException.class);
        then(sessionRecorder).should(never()).stop(any());
    }

    @Test
    @DisplayName("다른 회의 소속 세션이면 SessionNotFoundException")
    void 다른_회의_세션() {
        Session target = Session.create(999L, "주제", 20, List.of("목표"));
        ReflectionTestUtils.setField(target, "id", 1L);
        givenHost();
        given(sessionRepository.findById(1L)).willReturn(Optional.of(target));

        assertThatThrownBy(() -> sessionEndService.end(10L, 1L, 1L))
                .isInstanceOf(SessionNotFoundException.class);
    }

    @Test
    @DisplayName("세션이 존재하지 않으면 SessionNotFoundException")
    void 세션_없음() {
        givenHost();
        given(sessionRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> sessionEndService.end(10L, 999L, 1L))
                .isInstanceOf(SessionNotFoundException.class);
    }

    @Test
    @DisplayName("호출자가 참가자가 아니면 NotHostException")
    void 참가자_아님() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));

        assertThatThrownBy(() -> sessionEndService.end(10L, 1L, 999L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("호스트가 아니면 NotHostException")
    void 호스트_아님() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(
                        MeetingParticipant.host(10L, 1L),
                        MeetingParticipant.participant(10L, 2L)));

        assertThatThrownBy(() -> sessionEndService.end(10L, 1L, 2L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("진행 중인 세션을 모두 종료하고 각 녹음도 정지한다")
    void 진행중_일괄_종료() {
        Session first = session(1L);
        Session second = session(2L);
        first.start(Instant.now());
        second.start(Instant.now());
        given(sessionRepository.findByMeetingIdAndStatus(10L, SessionStatus.IN_PROGRESS))
                .willReturn(List.of(first, second));

        Instant endedAt = Instant.now();
        sessionEndService.endInProgress(10L, endedAt);

        assertThat(first.getStatus()).isEqualTo(SessionStatus.ENDED);
        assertThat(first.getEndedAt()).isEqualTo(endedAt);
        assertThat(second.getStatus()).isEqualTo(SessionStatus.ENDED);
        then(sessionRecorder).should().stop(1L);
        then(sessionRecorder).should().stop(2L);
    }

    @Test
    @DisplayName("진행 중인 세션이 없으면 아무것도 하지 않는다")
    void 진행중_없으면_무시() {
        given(sessionRepository.findByMeetingIdAndStatus(10L, SessionStatus.IN_PROGRESS))
                .willReturn(List.of());

        sessionEndService.endInProgress(10L, Instant.now());

        then(sessionRecorder).should(never()).stop(any());
    }
}
