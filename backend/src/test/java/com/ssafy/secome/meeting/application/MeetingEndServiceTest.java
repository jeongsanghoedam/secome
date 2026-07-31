package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import io.livekit.server.RoomServiceClient;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;
import retrofit2.Call;
import retrofit2.Response;

@ExtendWith(MockitoExtension.class)
class MeetingEndServiceTest {

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private RoomServiceClient roomServiceClient;

    @Mock
    private SessionEndService sessionEndService;

    private MeetingEndService meetingEndService;

    @BeforeEach
    void setUp() {
        meetingEndService = new MeetingEndService(
                meetingRepository, meetingParticipantRepository, roomServiceClient, sessionEndService);
    }

    private Meeting meeting(Long meetingId, Instant startAt) {
        Meeting meeting = Meeting.create(1L, "킥오프", startAt, startAt);
        ReflectionTestUtils.setField(meeting, "id", meetingId);
        return meeting;
    }

    @SuppressWarnings("unchecked")
    private Call<Void> deleteRoomCall(Response<Void> response) throws IOException {
        Call<Void> call = mock(Call.class);
        when(call.execute()).thenReturn(response);
        return call;
    }

    private Response<Void> success() {
        return Response.success(null);
    }

    private Response<Void> notFound() {
        return Response.error(404, ResponseBody.create("{}", MediaType.get("application/json")));
    }

    private Response<Void> serverError() {
        return Response.error(500, ResponseBody.create("{}", MediaType.get("application/json")));
    }

    private void stubHost(Long meetingId, Long hostId, Long participantId) {
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, hostId),
                MeetingParticipant.participant(meetingId, participantId)));
    }

    private void stubDeleteRoom(String roomName, Response<Void> response) throws IOException {
        Call<Void> call = deleteRoomCall(response);
        when(roomServiceClient.deleteRoom(roomName)).thenReturn(call);
    }

    @Test
    @DisplayName("회의가 없으면 MeetingNotFoundException")
    void 회의_없음() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> meetingEndService.end(1L, 1L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("이미 완전히 종료된 회의는 MeetingNotFoundException")
    void 이미_종료된_회의() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        meeting.beginEnding(Instant.now());
        meeting.end(Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));

        assertThatThrownBy(() -> meetingEndService.end(meetingId, 1L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("자연 종료 시각이 지났지만 아직 명시적으로 종료되지 않았으면 정상 종료 처리된다")
    void 자연_종료_시각이_지나도_명시적_종료만_본다() throws IOException {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now().minusSeconds(3600 * 24));
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("1", success());

        MeetingEndResult result = meetingEndService.end(meetingId, 1L);

        assertThat(result.meetingId()).isEqualTo(meetingId);
        assertThat(result.endedAt()).isNotNull();
        verify(roomServiceClient).deleteRoom("1");
    }

    @Test
    @DisplayName("호출자가 참가자 목록에 없으면 NotHostException")
    void 참가자_아님() {
        Long meetingId = 1L;
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting(meetingId, Instant.now())));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L)));

        assertThatThrownBy(() -> meetingEndService.end(meetingId, 999L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("호출자가 참가자이지만 호스트가 아니면 NotHostException")
    void 호스트가_아님() {
        Long meetingId = 1L;
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting(meetingId, Instant.now())));
        stubHost(meetingId, 1L, 2L);

        assertThatThrownBy(() -> meetingEndService.end(meetingId, 2L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("최초 종료: 선점 저장 후 deleteRoom 성공하면 완료까지 저장되고 endedAt이 채워진다")
    void 최초_정상_종료() throws IOException {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("1", success());

        MeetingEndResult result = meetingEndService.end(meetingId, 1L);

        verify(meetingRepository, times(2)).save(meeting);
        assertThat(result.endedAt()).isNotNull();
    }

    @Test
    @DisplayName("deleteRoom이 404(room 없었음)여도 정상 종료 처리된다")
    void deleteRoom_404도_정상_종료() throws IOException {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("1", notFound());

        MeetingEndResult result = meetingEndService.end(meetingId, 1L);

        assertThat(result.endedAt()).isNotNull();
    }

    @Test
    @DisplayName("선점 저장이 낙관적 락 충돌이면 MeetingNotFoundException, deleteRoom은 호출되지 않는다")
    void 선점_충돌() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenThrow(new ObjectOptimisticLockingFailureException(Meeting.class, meetingId));
        stubHost(meetingId, 1L, 2L);

        assertThatThrownBy(() -> meetingEndService.end(meetingId, 1L))
                .isInstanceOf(MeetingNotFoundException.class);
        verify(roomServiceClient, never()).deleteRoom(any());
        verify(sessionEndService, never()).endInProgress(any(), any());
    }

    @Test
    @DisplayName("회의를 종료하면 진행 중이던 세션도 종료된다")
    void 진행중_세션도_종료() throws IOException {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("1", success());

        meetingEndService.end(meetingId, 1L);

        verify(sessionEndService).endInProgress(eq(meetingId), any(Instant.class));
    }

    @Test
    @DisplayName("이미 선점된(ENDING) 회의에 재호출돼도 세션 정리는 건너뛰지 않는다")
    void 재호출시_세션_정리_재시도() throws IOException {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        meeting.beginEnding(Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("1", success());

        meetingEndService.end(meetingId, 1L);

        // 선점(beginEnding)은 건너뛰었지만 세션 정리는 건너뛰지 않는다.
        verify(meetingRepository, times(1)).save(meeting);
        verify(sessionEndService).endInProgress(eq(meetingId), any(Instant.class));
    }

    @Test
    @DisplayName("deleteRoom이 비정상 응답이어도 종료는 완료된다 — 룸 삭제는 뒷정리라 기록을 막지 않는다")
    void deleteRoom_실패해도_종료_완료() throws IOException {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("1", serverError());

        MeetingEndResult result = meetingEndService.end(meetingId, 1L);

        assertThat(result.endedAt()).isNotNull();
        // 선점 + 완료 두 번 저장됐다 = endStartedAt 만 남은 좀비가 되지 않았다
        verify(meetingRepository, times(2)).save(meeting);
        assertThat(meeting.isEnded()).isTrue();
        assertThat(meeting.isEnding()).isFalse();
    }

    @Test
    @DisplayName("재시도: 이미 선점된(ENDING) 회의는 선점 저장 없이 곧바로 deleteRoom부터 재시도한다")
    void 재시도_경로() throws IOException {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        meeting.beginEnding(Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("1", success());

        MeetingEndResult result = meetingEndService.end(meetingId, 1L);

        verify(meetingRepository, times(1)).save(meeting);
        assertThat(result.endedAt()).isNotNull();
    }

    @Test
    @DisplayName("완료 저장이 충돌해도 이미 끝난 상태로 확인되면 그 endedAt으로 성공 응답한다(멱등)")
    void 완료_충돌_이미_끝남() throws IOException {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        Instant confirmedEndedAt = Instant.now();
        Meeting confirmed = meeting(meetingId, Instant.now());
        confirmed.beginEnding(Instant.now());
        confirmed.end(confirmedEndedAt);

        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting), Optional.of(confirmed));
        when(meetingRepository.save(any(Meeting.class)))
                .thenReturn(meeting)
                .thenThrow(new ObjectOptimisticLockingFailureException(Meeting.class, meetingId));
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("1", success());

        MeetingEndResult result = meetingEndService.end(meetingId, 1L);

        assertThat(result.endedAt()).isEqualTo(confirmedEndedAt);
    }

    @Test
    @DisplayName("완료 저장이 충돌했는데 재조회해도 안 끝났으면 원래 예외를 그대로 던진다")
    void 완료_충돌_안_끝남() throws IOException {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        Meeting stillActive = meeting(meetingId, Instant.now());

        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting), Optional.of(stillActive));
        when(meetingRepository.save(any(Meeting.class)))
                .thenReturn(meeting)
                .thenThrow(new ObjectOptimisticLockingFailureException(Meeting.class, meetingId));
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("1", success());

        assertThatThrownBy(() -> meetingEndService.end(meetingId, 1L))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    @DisplayName("roomServiceClient.deleteRoom에 전달되는 room 이름은 정확히 meetingId 문자열이다")
    void room_이름_정확히_전달() throws IOException {
        Long meetingId = 42L;
        Meeting meeting = meeting(meetingId, Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingRepository.save(meeting)).thenReturn(meeting);
        stubHost(meetingId, 1L, 2L);
        stubDeleteRoom("42", success());

        meetingEndService.end(meetingId, 1L);

        verify(roomServiceClient).deleteRoom("42");
    }
}
