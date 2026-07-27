package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import io.livekit.server.RoomServiceClient;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import livekit.LivekitModels;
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
class HostTransferServiceTest {

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private RoomServiceClient roomServiceClient;

    private HostTransferService hostTransferService;

    @BeforeEach
    void setUp() {
        hostTransferService = new HostTransferService(meetingRepository, meetingParticipantRepository, roomServiceClient);
    }

    private Meeting activeMeeting(Long meetingId) {
        Meeting meeting = Meeting.create(1L, "킥오프", Instant.now(), Instant.now());
        ReflectionTestUtils.setField(meeting, "id", meetingId);
        return meeting;
    }

    private Meeting closedMeeting(Long meetingId) {
        Meeting meeting = activeMeeting(meetingId);
        meeting.beginEnding(Instant.now());
        meeting.end(Instant.now());
        return meeting;
    }

    private MeetingParticipant participant(Long id, Long meetingId, Long memberId, ParticipantRole role) {
        MeetingParticipant p = role == ParticipantRole.HOST
                ? MeetingParticipant.host(meetingId, memberId)
                : MeetingParticipant.participant(meetingId, memberId);
        ReflectionTestUtils.setField(p, "id", id);
        return p;
    }

    @SuppressWarnings("unchecked")
    private Call<List<LivekitModels.ParticipantInfo>> listParticipantsCall(
            Response<List<LivekitModels.ParticipantInfo>> response) throws IOException {
        Call<List<LivekitModels.ParticipantInfo>> call = mock(Call.class);
        when(call.execute()).thenReturn(response);
        return call;
    }

    private Response<List<LivekitModels.ParticipantInfo>> ok(String... identities) {
        return Response.success(List.of(identities).stream()
                .map(identity -> LivekitModels.ParticipantInfo.newBuilder().setIdentity(identity).build())
                .toList());
    }

    private Response<List<LivekitModels.ParticipantInfo>> serverError() {
        return Response.error(500, ResponseBody.create("{}", MediaType.get("application/json")));
    }

    private void stubLiveIdentities(String roomName, String... identities) throws IOException {
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(identities));
        when(roomServiceClient.listParticipants(roomName)).thenReturn(call);
    }

    @SuppressWarnings("unchecked")
    private Call<LivekitModels.ParticipantInfo> updateParticipantCall(Response<LivekitModels.ParticipantInfo> response)
            throws IOException {
        Call<LivekitModels.ParticipantInfo> call = mock(Call.class);
        when(call.execute()).thenReturn(response);
        return call;
    }

    private Response<LivekitModels.ParticipantInfo> okParticipant() {
        return Response.success(LivekitModels.ParticipantInfo.newBuilder().build());
    }

    private void stubUpdateParticipant(String roomName, String identity, ParticipantRole role) throws IOException {
        Call<LivekitModels.ParticipantInfo> call = updateParticipantCall(okParticipant());
        when(roomServiceClient.updateParticipant(roomName, identity, null, null, null, Map.of("role", role.name())))
                .thenReturn(call);
    }

    @Test
    @DisplayName("회의가 없으면 MeetingNotFoundException")
    void 회의_없음() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 1L, 101L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("회의가 이미 종료/종료 진행 중이면 MeetingNotFoundException(다른 대상에게 위임 시도)")
    void 종료된_회의_다른_대상() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(closedMeeting(1L)));

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 1L, 102L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("회의가 이미 종료/종료 진행 중이면 자기 자신에게 위임하는 요청도 MeetingNotFoundException")
    void 종료된_회의_자기_자신() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(closedMeeting(1L)));

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 1L, 101L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("호출자가 참가자 목록에 없으면 NotHostException")
    void 호출자가_참가자_아님() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(
                participant(101L, 1L, 1L, ParticipantRole.HOST)));

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 999L, 101L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("호출자가 참가자이지만 호스트가 아니면 NotHostException")
    void 호출자가_호스트_아님() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(
                participant(101L, 1L, 1L, ParticipantRole.HOST),
                participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT)));

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 2L, 101L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("대상 participantId가 초대 명단에 없으면 ParticipantNotFoundException")
    void 대상이_명단에_없음() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(
                participant(101L, 1L, 1L, ParticipantRole.HOST)));

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 1L, 999L))
                .isInstanceOf(ParticipantNotFoundException.class);
    }

    @Test
    @DisplayName("대상이 명단엔 있지만 지금 LiveKit에 접속 중이 아니면 ParticipantNotFoundException")
    void 대상이_미접속() throws IOException {
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(
                participant(101L, 1L, 1L, ParticipantRole.HOST),
                participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT)));
        stubLiveIdentities("1", "1"); // 대상(2)은 접속 중이 아님

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 1L, 102L))
                .isInstanceOf(ParticipantNotFoundException.class);

        verify(meetingParticipantRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("자기 자신에게 위임하면(회의는 진행 중) DB 저장/LiveKit 호출 없이 그대로 HOST 반환(멱등)")
    void 자기_자신에게_위임_멱등() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(
                participant(101L, 1L, 1L, ParticipantRole.HOST)));

        HostTransferResult result = hostTransferService.transfer(1L, 1L, 101L);

        assertThat(result.participantId()).isEqualTo(101L);
        assertThat(result.role()).isEqualTo(ParticipantRole.HOST);
        verify(meetingParticipantRepository, never()).saveAll(any());
        verify(roomServiceClient, never()).listParticipants(any());
    }

    @Test
    @DisplayName("정상 위임: 호스트 A가 접속 중인 참가자 B에게 위임하면 DB/LiveKit이 모두 갱신되고 B가 반환된다")
    void 정상_위임() throws IOException {
        MeetingParticipant hostA = participant(101L, 1L, 1L, ParticipantRole.HOST);
        MeetingParticipant participantB = participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT);
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(hostA, participantB));
        stubLiveIdentities("1", "1", "2");
        stubUpdateParticipant("1", "2", ParticipantRole.HOST);
        stubUpdateParticipant("1", "1", ParticipantRole.PARTICIPANT);

        HostTransferResult result = hostTransferService.transfer(1L, 1L, 102L);

        assertThat(hostA.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
        assertThat(participantB.getRole()).isEqualTo(ParticipantRole.HOST);
        verify(meetingParticipantRepository).saveAll(List.of(hostA, participantB));
        verify(roomServiceClient).updateParticipant("1", "2", null, null, null, Map.of("role", "HOST"));
        verify(roomServiceClient).updateParticipant("1", "1", null, null, null, Map.of("role", "PARTICIPANT"));
        assertThat(result.participantId()).isEqualTo(102L);
        assertThat(result.role()).isEqualTo(ParticipantRole.HOST);
    }

    @Test
    @DisplayName("정상 위임인데 구 호스트 A가 그 사이 이미 나가 있으면 B에 대해서만 attributes가 갱신된다")
    void 정상_위임_구호스트_이미_나감() throws IOException {
        MeetingParticipant hostA = participant(101L, 1L, 1L, ParticipantRole.HOST);
        MeetingParticipant participantB = participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT);
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(hostA, participantB));
        stubLiveIdentities("1", "2"); // A(1)는 목록에 없음
        stubUpdateParticipant("1", "2", ParticipantRole.HOST);

        hostTransferService.transfer(1L, 1L, 102L);

        verify(roomServiceClient).updateParticipant("1", "2", null, null, null, Map.of("role", "HOST"));
        verify(roomServiceClient, never()).updateParticipant("1", "1", null, null, null, Map.of("role", "PARTICIPANT"));
    }

    @Test
    @DisplayName("listParticipants 호출 자체가 비정상 응답이면 LiveKitCommunicationException, saveAll은 호출되지 않는다")
    void listParticipants_비정상_응답() throws IOException {
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(
                participant(101L, 1L, 1L, ParticipantRole.HOST),
                participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT)));
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(serverError());
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 1L, 102L))
                .isInstanceOf(LiveKitCommunicationException.class);

        verify(meetingParticipantRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("target 접속 확인은 통과했지만 saveAll 직전 재확인에서 회의가 이미 종료되어 있으면 MeetingNotFoundException")
    void saveAll_직전_재확인에서_종료_확인() throws IOException {
        MeetingParticipant hostA = participant(101L, 1L, 1L, ParticipantRole.HOST);
        MeetingParticipant participantB = participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT);
        when(meetingRepository.findById(1L)).thenReturn(
                Optional.of(activeMeeting(1L)), Optional.of(closedMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(hostA, participantB));
        stubLiveIdentities("1", "1", "2");

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 1L, 102L))
                .isInstanceOf(MeetingNotFoundException.class);

        verify(meetingParticipantRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("saveAll이 동시 위임 충돌(낙관적 락 예외)을 던지면 NotHostException으로 변환된다")
    void 동시_위임_충돌() throws IOException {
        MeetingParticipant hostA = participant(101L, 1L, 1L, ParticipantRole.HOST);
        MeetingParticipant participantB = participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT);
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(hostA, participantB));
        stubLiveIdentities("1", "1", "2");
        when(meetingParticipantRepository.saveAll(List.of(hostA, participantB)))
                .thenThrow(new ObjectOptimisticLockingFailureException(MeetingParticipant.class, 101L));

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 1L, 102L))
                .isInstanceOf(NotHostException.class);
    }

    @Test
    @DisplayName("호스트가 LiveKit에 없으면 참가자 본인이 셀프 클레임으로 호스트가 된다")
    void 호스트_부재중_본인_셀프클레임_성공() throws IOException {
        MeetingParticipant hostA = participant(101L, 1L, 1L, ParticipantRole.HOST);
        MeetingParticipant participantB = participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT);
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(hostA, participantB));
        stubLiveIdentities("1", "2"); // 호스트(1)는 이미 LiveKit에 없음
        stubUpdateParticipant("1", "2", ParticipantRole.HOST);

        HostTransferResult result = hostTransferService.transfer(1L, 2L, 102L);

        assertThat(hostA.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
        assertThat(participantB.getRole()).isEqualTo(ParticipantRole.HOST);
        verify(meetingParticipantRepository).saveAll(List.of(hostA, participantB));
        assertThat(result.participantId()).isEqualTo(102L);
        assertThat(result.role()).isEqualTo(ParticipantRole.HOST);
    }

    @Test
    @DisplayName("호스트가 아직 LiveKit에 있으면 참가자 본인의 셀프 클레임도 거부된다")
    void 호스트가_LiveKit에_살아있으면_셀프클레임_거부() throws IOException {
        MeetingParticipant hostA = participant(101L, 1L, 1L, ParticipantRole.HOST);
        MeetingParticipant participantB = participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT);
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(hostA, participantB));
        stubLiveIdentities("1", "1", "2"); // 호스트(1)가 아직 LiveKit에 있음

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 2L, 102L))
                .isInstanceOf(NotHostException.class);

        verify(meetingParticipantRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("호스트가 아닌 호출자가 본인이 아닌 다른 대상을 지정하면 호스트 부재여도 거부된다")
    void 본인이_아닌_대상으로는_호스트_부재여도_거부() {
        MeetingParticipant hostA = participant(101L, 1L, 1L, ParticipantRole.HOST);
        MeetingParticipant participantB = participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT);
        MeetingParticipant participantC = participant(103L, 1L, 3L, ParticipantRole.PARTICIPANT);
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L))
                .thenReturn(List.of(hostA, participantB, participantC));

        assertThatThrownBy(() -> hostTransferService.transfer(1L, 2L, 103L))
                .isInstanceOf(NotHostException.class);

        verify(roomServiceClient, never()).listParticipants(any());
    }

    @Test
    @DisplayName("신규 호스트에 대한 attributes 갱신이 DB 저장 이후 실패해도 예외 없이 정상 반환된다")
    void 신규_호스트_attributes_갱신_실패해도_정상_반환() throws IOException {
        MeetingParticipant hostA = participant(101L, 1L, 1L, ParticipantRole.HOST);
        MeetingParticipant participantB = participant(102L, 1L, 2L, ParticipantRole.PARTICIPANT);
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(activeMeeting(1L)));
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(hostA, participantB));
        stubLiveIdentities("1", "1", "2");
        Call<LivekitModels.ParticipantInfo> failingCall = mock(Call.class);
        when(failingCall.execute()).thenThrow(new IOException("연결 실패"));
        when(roomServiceClient.updateParticipant("1", "2", null, null, null, Map.of("role", "HOST")))
                .thenReturn(failingCall);
        stubUpdateParticipant("1", "1", ParticipantRole.PARTICIPANT);

        HostTransferResult result = hostTransferService.transfer(1L, 1L, 102L);

        assertThat(result.participantId()).isEqualTo(102L);
        assertThat(result.role()).isEqualTo(ParticipantRole.HOST);
    }
}
