package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import java.util.List;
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

    @InjectMocks
    private SessionService sessionService;

    private SetSessionsCommand.Item item(String topic) {
        return new SetSessionsCommand.Item(topic, 20, List.of("목표"));
    }

    @Test
    @DisplayName("참가자가 교체하면 기존 세션을 삭제하고 새로 저장한다")
    void 교체_저장() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));
        given(sessionRepository.saveAll(any()))
                .willReturn(List.of(Session.create(10L, "주제A", 20, List.of("목표"))));

        List<SessionView> views = sessionService.replace(
                new SetSessionsCommand(10L, 1L, List.of(item("주제A"))));

        verify(sessionRepository).deleteByMeetingId(10L);
        assertThat(views).extracting(SessionView::topic).containsExactly("주제A");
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
        given(sessionRepository.findByMeetingId(10L))
                .willReturn(List.of(Session.create(10L, "주제A", 20, List.of("목표"))));

        List<SessionView> views = sessionService.getSessions(10L, 1L);

        assertThat(views).extracting(SessionView::topic).containsExactly("주제A");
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
