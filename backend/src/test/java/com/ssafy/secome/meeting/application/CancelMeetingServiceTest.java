package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingNotModifiableException;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CancelMeetingServiceTest {

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private SessionEndService sessionEndService;

    private CancelMeetingService cancelMeetingService;

    @BeforeEach
    void setUp() {
        cancelMeetingService = new CancelMeetingService(
                meetingRepository, meetingParticipantRepository, sessionEndService);
    }

    private Meeting meeting(Long meetingId, Instant startAt) {
        Meeting meeting = Meeting.create(1L, "킥오프", startAt, startAt);
        ReflectionTestUtils.setField(meeting, "id", meetingId);
        return meeting;
    }

    @Test
    @DisplayName("회의가 없으면 MeetingNotFoundException")
    void 회의_없음() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cancelMeetingService.cancel(1L, 1L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("호출자가 참가자 목록에 없으면 NotHostException")
    void 참가자_아님() {
        Long meetingId = 1L;
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting(meetingId, Instant.now())));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L)));

        assertThatThrownBy(() -> cancelMeetingService.cancel(meetingId, 999L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("호출자가 참가자이지만 호스트가 아니면 NotHostException")
    void 호스트가_아님() {
        Long meetingId = 1L;
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting(meetingId, Instant.now())));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L),
                MeetingParticipant.participant(meetingId, 2L)));

        assertThatThrownBy(() -> cancelMeetingService.cancel(meetingId, 2L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("호스트가 예약 상태의 회의를 취소하면 canceledAt이 채워진 결과를 반환한다")
    void 정상_취소() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L),
                MeetingParticipant.participant(meetingId, 2L)));

        MeetingCancelResult result = cancelMeetingService.cancel(meetingId, 1L);

        assertThat(result.meetingId()).isEqualTo(meetingId);
        assertThat(result.canceledAt()).isNotNull();
        assertThat(meeting.isCanceled()).isTrue();
    }

    @Test
    @DisplayName("이미 취소된 회의를 다시 취소하면 MeetingNotModifiableException")
    void 이미_취소된_회의() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        meeting.cancel(Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L)));

        assertThatThrownBy(() -> cancelMeetingService.cancel(meetingId, 1L))
                .isInstanceOf(MeetingNotModifiableException.class);
    }

    @Test
    @DisplayName("저장이 낙관적 락 충돌인데 재조회 결과 이미 취소돼 있으면 그 canceledAt으로 성공 응답한다(멱등)")
    void 저장_충돌_이미_취소됨() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        Instant confirmedCanceledAt = Instant.now();
        Meeting confirmed = meeting(meetingId, Instant.now());
        confirmed.cancel(confirmedCanceledAt);

        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting), Optional.of(confirmed));
        when(meetingRepository.save(any(Meeting.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(Meeting.class, meetingId));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L)));

        MeetingCancelResult result = cancelMeetingService.cancel(meetingId, 1L);

        assertThat(result.canceledAt()).isEqualTo(confirmedCanceledAt);
    }

    @Test
    @DisplayName("저장이 낙관적 락 충돌인데 재조회해도 취소돼 있지 않으면 MeetingCancelConflictException")
    void 저장_충돌_취소_안됨() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        Meeting stillScheduled = meeting(meetingId, Instant.now());

        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting), Optional.of(stillScheduled));
        when(meetingRepository.save(any(Meeting.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(Meeting.class, meetingId));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L)));

        assertThatThrownBy(() -> cancelMeetingService.cancel(meetingId, 1L))
                .isInstanceOf(MeetingCancelConflictException.class);
    }

    @Test
    @DisplayName("회의를 취소하면 진행 중이던 세션도 종료된다")
    void 취소가_진행중_세션을_닫는다() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L)));

        cancelMeetingService.cancel(meetingId, 1L);

        verify(sessionEndService).endInProgress(eq(meetingId), any(Instant.class));
    }

    @Test
    @DisplayName("취소가 거부되면 세션은 건드리지 않는다")
    void 취소_거부시_세션_유지() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        meeting.cancel(Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L)));

        assertThatThrownBy(() -> cancelMeetingService.cancel(meetingId, 1L))
                .isInstanceOf(MeetingNotModifiableException.class);

        verify(sessionEndService, never()).endInProgress(any(), any());
    }
}
