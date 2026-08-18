package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.global.WebPushProperties;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingNotificationLog;
import com.ssafy.secome.meeting.domain.MeetingNotificationLogRepository;
import com.ssafy.secome.meeting.domain.MeetingNotificationType;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.notification.application.SendPushCommand;
import com.ssafy.secome.notification.application.SendPushService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class MeetingNotificationSchedulerTest {

    private MeetingRepository meetingRepository;
    private MeetingParticipantRepository participantRepository;
    private MeetingNotificationLogRepository logRepository;
    private SendPushService sendPushService;
    private MeetingNotificationScheduler scheduler;

    @BeforeEach
    void setUp() {
        meetingRepository = mock(MeetingRepository.class);
        participantRepository = mock(MeetingParticipantRepository.class);
        logRepository = mock(MeetingNotificationLogRepository.class);
        sendPushService = mock(SendPushService.class);
        WebPushProperties properties = new WebPushProperties(null, 5);
        scheduler = new MeetingNotificationScheduler(
                meetingRepository, participantRepository, logRepository, sendPushService, properties);
        when(participantRepository.findByMeetingId(any()))
                .thenReturn(List.of(MeetingParticipant.participant(1L, 42L)));
    }

    @Test
    void 예정시각이_지난_회의는_시작_알림을_보낸다() {
        givenMeetings(meetingAt(Instant.now().minus(Duration.ofMinutes(1))));

        scheduler.run();

        assertSent(MeetingNotificationType.STARTED);
    }

    @Test
    void 예정시각이_리드타임_이내로_다가온_회의는_예고_알림을_보낸다() {
        givenMeetings(meetingAt(Instant.now().plus(Duration.ofMinutes(2))));

        scheduler.run();

        assertSent(MeetingNotificationType.REMINDER);
    }

    @Test
    void 이미_보낸_알림은_다시_보내지_않는다() {
        givenMeetings(meetingAt(Instant.now().minus(Duration.ofMinutes(1))));
        when(logRepository.existsByMeetingIdAndType(any(), any())).thenReturn(true);

        scheduler.run();

        verify(sendPushService, never()).send(any());
        verify(logRepository, never()).save(any());
    }

    @Test
    void 참가자가_없으면_보내지도_기록하지도_않는다() {
        givenMeetings(meetingAt(Instant.now().minus(Duration.ofMinutes(1))));
        when(participantRepository.findByMeetingId(any())).thenReturn(List.of());

        scheduler.run();

        verify(sendPushService, never()).send(any());
        verify(logRepository, never()).save(any());
    }

    @Test
    void 조회창은_그레이스_이전부터_리드타임_이후까지다() {
        Instant before = Instant.now();
        scheduler.run();
        Instant after = Instant.now();

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(meetingRepository).findByStartAtBetween(from.capture(), to.capture());

        // from = now - STARTED_GRACE(10분): 앱이 죽어 있던 동안 놓친 시작 알림을 따라잡는 창.
        assertThat(from.getValue())
                .isBetween(before.minus(Duration.ofMinutes(10)), after.minus(Duration.ofMinutes(10)));
        // to = now + 리드타임(5분): 곧 시작할 회의 예고.
        assertThat(to.getValue())
                .isBetween(before.plus(Duration.ofMinutes(5)), after.plus(Duration.ofMinutes(5)));
    }

    private void givenMeetings(Meeting... meetings) {
        when(meetingRepository.findByStartAtBetween(any(), any())).thenReturn(List.of(meetings));
    }

    private Meeting meetingAt(Instant startAt) {
        Meeting meeting = Meeting.create(1L, "스프린트 회고", startAt, startAt);
        ReflectionTestUtils.setField(meeting, "id", 7L); // id 는 DB 생성이라 테스트에서 심는다.
        return meeting;
    }

    private void assertSent(MeetingNotificationType type) {
        ArgumentCaptor<SendPushCommand> command = ArgumentCaptor.forClass(SendPushCommand.class);
        verify(sendPushService).send(command.capture());
        assertThat(command.getValue().memberIds()).containsExactly(42L);

        ArgumentCaptor<MeetingNotificationLog> log = ArgumentCaptor.forClass(MeetingNotificationLog.class);
        verify(logRepository).save(log.capture());
        assertThat(log.getValue().getType()).isEqualTo(type);
    }
}
