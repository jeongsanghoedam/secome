package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import io.livekit.server.RoomServiceClient;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import livekit.LivekitModels;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import retrofit2.Call;
import retrofit2.Response;

@ExtendWith(MockitoExtension.class)
class ConnectedMemberServiceTest {

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @Mock
    private RoomServiceClient roomServiceClient;

    @Mock
    private MemberReader memberReader;

    private ConnectedMemberService connectedMemberService;

    @BeforeEach
    void setUp() {
        connectedMemberService = new ConnectedMemberService(
                meetingRepository, meetingParticipantRepository, projectMembershipReader, roomServiceClient,
                memberReader);
    }

    private Meeting meeting(Long meetingId, Long projectId) {
        Meeting meeting = Meeting.create(projectId, "킥오프", Instant.now(), Instant.now());
        ReflectionTestUtils.setField(meeting, "id", meetingId);
        return meeting;
    }

    @SuppressWarnings("unchecked")
    private Call<List<LivekitModels.ParticipantInfo>> listParticipantsCall(
            Response<List<LivekitModels.ParticipantInfo>> response) throws IOException {
        Call<List<LivekitModels.ParticipantInfo>> call = mock(Call.class);
        when(call.execute()).thenReturn(response);
        return call;
    }

    private Response<List<LivekitModels.ParticipantInfo>> ok(List<LivekitModels.ParticipantInfo> participants) {
        return Response.success(participants);
    }

    private Response<List<LivekitModels.ParticipantInfo>> notFound() {
        return Response.error(404, ResponseBody.create("{}", MediaType.get("application/json")));
    }

    private Response<List<LivekitModels.ParticipantInfo>> serverError() {
        return Response.error(500, ResponseBody.create("{}", MediaType.get("application/json")));
    }

    private LivekitModels.TrackInfo track(LivekitModels.TrackSource source, boolean muted) {
        return LivekitModels.TrackInfo.newBuilder().setSource(source).setMuted(muted).build();
    }

    private void stubMeeting(Long meetingId, Long projectId, Long callerId) {
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting(meetingId, projectId)));
        when(projectMembershipReader.isMember(projectId, callerId)).thenReturn(true);
    }

    @Test
    @DisplayName("회의가 없으면 MeetingNotFoundException")
    void 회의_없음() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> connectedMemberService.list(1L, 1L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("호출자가 프로젝트 멤버가 아니면 NotProjectMemberException")
    void 프로젝트_멤버_아님() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.of(meeting(1L, 10L)));
        when(projectMembershipReader.isMember(10L, 999L)).thenReturn(false);

        assertThatThrownBy(() -> connectedMemberService.list(1L, 999L))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("LiveKit에 아무도 없으면 빈 결과")
    void 빈_결과() throws IOException {
        stubMeeting(1L, 10L, 1L);
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of()));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("listParticipants가 404(room 없음)면 빈 결과")
    void room_없음_빈_결과() throws IOException {
        stubMeeting(1L, 10L, 1L);
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(notFound());
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("정상 참가자: role은 DB 기준, MICROPHONE unmuted/CAMERA muted가 정확히 반영된다")
    void 정상_참가자() throws IOException {
        stubMeeting(1L, 10L, 1L);
        MeetingParticipant invited = MeetingParticipant.host(1L, 5L);
        ReflectionTestUtils.setField(invited, "id", 101L);
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(invited));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("5")
                .setJoinedAtMs(1_753_000_000_000L)
                .addTracks(track(LivekitModels.TrackSource.MICROPHONE, false))
                .addTracks(track(LivekitModels.TrackSource.CAMERA, true))
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).hasSize(1);
        ConnectedMember status = result.get(0);
        assertThat(status.participantId()).isEqualTo(101L);
        assertThat(status.memberId()).isEqualTo(5L);
        assertThat(status.role()).isEqualTo(ParticipantRole.HOST);
        assertThat(status.micEnabled()).isTrue();
        assertThat(status.camEnabled()).isFalse();
        assertThat(status.connectedAt()).isEqualTo(Instant.ofEpochMilli(1_753_000_000_000L));
    }

    @Test
    @DisplayName("회원 프로필을 찾으면 name/email/profileImageUrl이 채워진다")
    void 프로필_있으면_채워짐() throws IOException {
        stubMeeting(1L, 10L, 1L);
        MeetingParticipant invited = MeetingParticipant.host(1L, 5L);
        ReflectionTestUtils.setField(invited, "id", 101L);
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(invited));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("5")
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);
        when(memberReader.profilesOf(Set.of(5L)))
                .thenReturn(Map.of(5L, new MemberProfile(5L, "재은", "jaeeun@example.com", "https://img/5.png")));

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).hasSize(1);
        ConnectedMember status = result.get(0);
        assertThat(status.name()).isEqualTo("재은");
        assertThat(status.email()).isEqualTo("jaeeun@example.com");
        assertThat(status.profileImageUrl()).isEqualTo("https://img/5.png");
    }

    @Test
    @DisplayName("회원 프로필을 못 찾으면(탈퇴 등) name/email/profileImageUrl은 null이고 예외를 던지지 않는다")
    void 프로필_없으면_null로_채워짐() throws IOException {
        stubMeeting(1L, 10L, 1L);
        when(meetingParticipantRepository.findByMeetingId(1L))
                .thenReturn(List.of(MeetingParticipant.host(1L, 5L)));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("5")
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);
        when(memberReader.profilesOf(Set.of(5L))).thenReturn(Map.of());

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).hasSize(1);
        ConnectedMember status = result.get(0);
        assertThat(status.name()).isNull();
        assertThat(status.email()).isNull();
        assertThat(status.profileImageUrl()).isNull();
    }

    @Test
    @DisplayName("카메라는 꺼져 있고 화면 공유만 켜져 있으면 camEnabled=false다(화면공유를 카메라로 오판하지 않음)")
    void 카메라_꺼짐_화면공유만_켜짐_camEnabled_false() throws IOException {
        stubMeeting(1L, 10L, 1L);
        when(meetingParticipantRepository.findByMeetingId(1L))
                .thenReturn(List.of(MeetingParticipant.host(1L, 5L)));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("5")
                .addTracks(track(LivekitModels.TrackSource.CAMERA, true))
                .addTracks(track(LivekitModels.TrackSource.SCREEN_SHARE, false))
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result.get(0).camEnabled()).isFalse();
    }

    @Test
    @DisplayName("마이크는 꺼져 있고 화면 공유 오디오만 켜져 있으면 micEnabled=false다(화면공유 오디오를 마이크로 오판하지 않음)")
    void 마이크_꺼짐_화면공유오디오만_켜짐_micEnabled_false() throws IOException {
        stubMeeting(1L, 10L, 1L);
        when(meetingParticipantRepository.findByMeetingId(1L))
                .thenReturn(List.of(MeetingParticipant.host(1L, 5L)));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("5")
                .addTracks(track(LivekitModels.TrackSource.MICROPHONE, true))
                .addTracks(track(LivekitModels.TrackSource.SCREEN_SHARE_AUDIO, false))
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result.get(0).micEnabled()).isFalse();
    }

    @Test
    @DisplayName("카메라와 화면 공유가 둘 다 켜져 있으면 camEnabled=true다")
    void 카메라_화면공유_둘다_켜짐_camEnabled_true() throws IOException {
        stubMeeting(1L, 10L, 1L);
        when(meetingParticipantRepository.findByMeetingId(1L))
                .thenReturn(List.of(MeetingParticipant.host(1L, 5L)));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("5")
                .addTracks(track(LivekitModels.TrackSource.CAMERA, false))
                .addTracks(track(LivekitModels.TrackSource.SCREEN_SHARE, false))
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result.get(0).camEnabled()).isTrue();
    }

    @Test
    @DisplayName("role은 LiveKit attributes와 무관하게 항상 DB(초대 레코드)의 role을 반환한다")
    void role은_attributes와_무관하게_DB_role을_반환한다() throws IOException {
        stubMeeting(1L, 10L, 1L);
        when(meetingParticipantRepository.findByMeetingId(1L))
                .thenReturn(List.of(MeetingParticipant.participant(1L, 7L)));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("7")
                .putAttributes("role", "OWNER") // ParticipantRole에 없는 값이어도 이제 안 읽으므로 무관
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).role()).isEqualTo(ParticipantRole.PARTICIPANT);
    }

    @Test
    @DisplayName("초대 명단에 없는 LiveKit 참가자는 결과에서 제외된다")
    void 초대_명단에_없으면_제외() throws IOException {
        stubMeeting(1L, 10L, 1L);
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of());

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("999")
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("identity가 숫자가 아니면 예외 없이 결과에서 제외된다")
    void identity가_숫자가_아니면_제외() throws IOException {
        stubMeeting(1L, 10L, 1L);
        when(meetingParticipantRepository.findByMeetingId(1L))
                .thenReturn(List.of(MeetingParticipant.host(1L, 5L)));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("not-a-number")
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("녹화(EGRESS) 참가자는 결과에서 제외되고 회원 참가자만 남는다")
    void 녹화_참가자는_제외() throws IOException {
        stubMeeting(1L, 10L, 1L);
        when(meetingParticipantRepository.findByMeetingId(1L))
                .thenReturn(List.of(MeetingParticipant.host(1L, 5L)));

        LivekitModels.ParticipantInfo egress = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("EG_oRzibqMSybUQ")
                .setKind(LivekitModels.ParticipantInfo.Kind.EGRESS)
                .build();
        LivekitModels.ParticipantInfo member = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("5")
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(egress, member)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).memberId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("초대 명단에 동일 memberId 중복 레코드가 있으면 participantId가 더 작은 쪽으로 병합되고 예외 없이 처리된다")
    void 중복_memberId는_작은_ID로_병합() throws IOException {
        stubMeeting(1L, 10L, 1L);
        MeetingParticipant lower = MeetingParticipant.participant(1L, 5L);
        ReflectionTestUtils.setField(lower, "id", 201L);
        MeetingParticipant higher = MeetingParticipant.participant(1L, 5L);
        ReflectionTestUtils.setField(higher, "id", 202L);
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(lower, higher));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("5")
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).participantId()).isEqualTo(201L);
    }

    @Test
    @DisplayName("중복 memberId 병합 결과는 DB 조회 순서가 뒤바뀌어도 동일하다(작은 ID 고정)")
    void 중복_memberId_병합은_조회_순서와_무관() throws IOException {
        stubMeeting(1L, 10L, 1L);
        MeetingParticipant lower = MeetingParticipant.participant(1L, 5L);
        ReflectionTestUtils.setField(lower, "id", 201L);
        MeetingParticipant higher = MeetingParticipant.participant(1L, 5L);
        ReflectionTestUtils.setField(higher, "id", 202L);
        when(meetingParticipantRepository.findByMeetingId(1L)).thenReturn(List.of(higher, lower));

        LivekitModels.ParticipantInfo p = LivekitModels.ParticipantInfo.newBuilder()
                .setIdentity("5")
                .build();
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of(p)));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        List<ConnectedMember> result = connectedMemberService.list(1L, 1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).participantId()).isEqualTo(201L);
    }

    @Test
    @DisplayName("listParticipants가 404가 아닌 비정상 응답이면 LiveKitCommunicationException")
    void listParticipants_비정상_응답() throws IOException {
        stubMeeting(1L, 10L, 1L);
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(serverError());
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        assertThatThrownBy(() -> connectedMemberService.list(1L, 1L))
                .isInstanceOf(LiveKitCommunicationException.class);
    }
}
