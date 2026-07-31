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
import com.ssafy.secome.meeting.domain.SessionRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SessionStartServiceTest {

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private SessionRecorder sessionRecorder;

    @InjectMocks
    private SessionStartService sessionStartService;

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
    @DisplayName("첫 세션은 앞선 세션이 없으므로 바로 시작할 수 있다")
    void 첫_세션_시작() {
        Session first = session(1L);
        givenHost();
        given(sessionRepository.findByMeetingIdOrderById(10L)).willReturn(List.of(first));

        SessionResult result = sessionStartService.start(10L, 1L, 1L);

        assertThat(result.status()).isEqualTo("IN_PROGRESS");
        assertThat(result.startedAt()).isNotNull();
    }

    @Test
    @DisplayName("이전 세션이 모두 ENDED면 다음 세션을 시작할 수 있다")
    void 이전_세션_종료후_다음_시작() {
        Session first = session(1L);
        first.start(Instant.now());
        first.end(Instant.now());
        Session second = session(2L);
        givenHost();
        given(sessionRepository.findByMeetingIdOrderById(10L)).willReturn(List.of(first, second));

        SessionResult result = sessionStartService.start(10L, 2L, 1L);

        assertThat(result.id()).isEqualTo(2L);
        assertThat(result.status()).isEqualTo("IN_PROGRESS");
    }

    @Test
    @DisplayName("세션을 시작하면 그 세션의 녹음도 시작한다")
    void 시작하면_녹음도_시작() {
        givenHost();
        given(sessionRepository.findByMeetingIdOrderById(10L)).willReturn(List.of(session(1L)));

        sessionStartService.start(10L, 1L, 1L);

        then(sessionRecorder).should().start(10L, 1L);
    }

    @Test
    @DisplayName("세션을 시작하지 못하면 녹음도 시작하지 않는다")
    void 시작_실패하면_녹음_안함() {
        Session first = session(1L);
        Session second = session(2L);
        givenHost();
        given(sessionRepository.findByMeetingIdOrderById(10L)).willReturn(List.of(first, second));

        assertThatThrownBy(() -> sessionStartService.start(10L, 2L, 1L))
                .isInstanceOf(SessionOutOfOrderException.class);
        then(sessionRecorder).should(never()).start(any(), any());
    }

    @Test
    @DisplayName("이전 세션이 아직 종료되지 않았으면 SessionOutOfOrderException")
    void 이전_세션_미종료면_예외() {
        Session first = session(1L);
        Session second = session(2L);
        givenHost();
        given(sessionRepository.findByMeetingIdOrderById(10L)).willReturn(List.of(first, second));

        assertThatThrownBy(() -> sessionStartService.start(10L, 2L, 1L))
                .isInstanceOf(SessionOutOfOrderException.class);
    }

    @Test
    @DisplayName("세션이 존재하지 않으면 SessionNotFoundException")
    void 세션_없음() {
        givenHost();
        given(sessionRepository.findByMeetingIdOrderById(10L)).willReturn(List.of());

        assertThatThrownBy(() -> sessionStartService.start(10L, 999L, 1L))
                .isInstanceOf(SessionNotFoundException.class);
    }

    @Test
    @DisplayName("호출자가 참가자가 아니면 NotHostException")
    void 참가자_아님() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));

        assertThatThrownBy(() -> sessionStartService.start(10L, 1L, 999L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("호출자가 참가자이지만 호스트가 아니면 NotHostException")
    void 호스트_아님() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(
                        MeetingParticipant.host(10L, 1L),
                        MeetingParticipant.participant(10L, 2L)));

        assertThatThrownBy(() -> sessionStartService.start(10L, 1L, 2L))
                .isInstanceOf(NotHostException.class);
    }
}
