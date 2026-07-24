package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.secome.global.WebPushProperties;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import io.livekit.server.RoomServiceClient;
import java.io.IOException;
import java.time.Instant;
import java.util.Base64;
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
import org.springframework.test.util.ReflectionTestUtils;
import retrofit2.Call;
import retrofit2.Response;

@ExtendWith(MockitoExtension.class)
class MeetingJoinServiceTest {

    private static final String LIVEKIT_URL = "wss://secome-test.livekit.cloud";

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private RoomServiceClient roomServiceClient;

    private MeetingJoinService meetingJoinService;

    @BeforeEach
    void setUp() {
        meetingJoinService = new MeetingJoinService(
                meetingRepository, meetingParticipantRepository, sessionRepository, roomServiceClient,
                new WebPushProperties(null, 5));
        ReflectionTestUtils.setField(meetingJoinService, "livekitUrl", LIVEKIT_URL);
        ReflectionTestUtils.setField(meetingJoinService, "apiKey", "test-api-key");
        ReflectionTestUtils.setField(meetingJoinService, "apiSecret", "test-api-secret");
    }

    private Meeting meeting(Long meetingId, Instant startAt) {
        Meeting meeting = Meeting.create(1L, "킥오프", startAt, startAt);
        ReflectionTestUtils.setField(meeting, "id", meetingId);
        return meeting;
    }

    private void stubInvited(Long meetingId, Instant startAt, Long hostId, Long participantId) {
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting(meetingId, startAt)));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, hostId),
                MeetingParticipant.participant(meetingId, participantId)));
        when(sessionRepository.findByMeetingId(meetingId))
                .thenReturn(List.of(Session.create(meetingId, "주제", 20, List.of("목표"))));
    }

    @SuppressWarnings("unchecked")
    private Call<List<LivekitModels.ParticipantInfo>> listParticipantsCall(Response<List<LivekitModels.ParticipantInfo>> response)
            throws IOException {
        Call<List<LivekitModels.ParticipantInfo>> call = mock(Call.class);
        when(call.execute()).thenReturn(response);
        return call;
    }

    @SuppressWarnings("unchecked")
    private Call<LivekitModels.Room> createRoomCall(Response<LivekitModels.Room> response) throws IOException {
        Call<LivekitModels.Room> call = mock(Call.class);
        when(call.execute()).thenReturn(response);
        return call;
    }

    private Response<List<LivekitModels.ParticipantInfo>> notFound() {
        return Response.error(404, ResponseBody.create("{}", MediaType.get("application/json")));
    }

    private Response<List<LivekitModels.ParticipantInfo>> ok(List<LivekitModels.ParticipantInfo> participants) {
        return Response.success(participants);
    }

    private LivekitModels.ParticipantInfo participant(String identity) {
        return LivekitModels.ParticipantInfo.newBuilder().setIdentity(identity).build();
    }

    @Test
    @DisplayName("초대 안 된 사용자는 NotInvitedException")
    void 초대_안됨() {
        stubInvited(1L, Instant.now(), 1L, 2L);

        assertThatThrownBy(() -> meetingJoinService.join(1L, 999L))
                .isInstanceOf(NotInvitedException.class);
    }

    @Test
    @DisplayName("회의를 찾을 수 없으면 MeetingNotFoundException")
    void 회의_없음() {
        when(meetingRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> meetingJoinService.join(1L, 2L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("종료된 회의(endAt 경계 포함)는 MeetingNotFoundException")
    void 종료된_회의() {
        Long meetingId = 1L;
        when(meetingRepository.findById(meetingId))
                .thenReturn(Optional.of(meeting(meetingId, Instant.now().minusSeconds(3600))));
        when(sessionRepository.findByMeetingId(meetingId))
                .thenReturn(List.of(Session.create(meetingId, "주제", 20, List.of("목표"))));

        assertThatThrownBy(() -> meetingJoinService.join(1L, 2L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("입장 창이 열리기 전(시작 리드타임 이전)이면 MeetingNotOpenException")
    void 입장_창_이전() {
        stubInvited(1L, Instant.now().plus(java.time.Duration.ofDays(1)), 1L, 2L);

        assertThatThrownBy(() -> meetingJoinService.join(1L, 2L))
                .isInstanceOf(MeetingNotOpenException.class);
    }

    @Test
    @DisplayName("세션 계획이 없는 회의는 시작 시각이 지나도 자동 종료되지 않아 정상 입장한다")
    void 세션_없는_회의_정시_입장() throws IOException {
        Long meetingId = 1L;
        when(meetingRepository.findById(meetingId))
                .thenReturn(Optional.of(meeting(meetingId, Instant.now())));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L),
                MeetingParticipant.participant(meetingId, 2L)));
        when(sessionRepository.findByMeetingId(meetingId)).thenReturn(List.of());
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of()));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        MeetingJoinResult result = meetingJoinService.join(1L, 2L);

        assertThat(result.role()).isEqualTo(ParticipantRole.PARTICIPANT);
    }

    @Test
    @DisplayName("자연 종료 시각 전이지만 명시적으로 종료된 회의는 MeetingNotFoundException")
    void 명시적으로_종료된_회의() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        meeting.beginEnding(Instant.now());
        meeting.end(Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));

        assertThatThrownBy(() -> meetingJoinService.join(1L, 2L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("자연 종료 시각 전이지만 종료 진행 중(ENDING)인 회의도 MeetingNotFoundException")
    void 종료_진행중인_회의() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId, Instant.now());
        meeting.beginEnding(Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));

        assertThatThrownBy(() -> meetingJoinService.join(1L, 2L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("입장 절차가 진행되는 동안 회의가 종료되면 토큰 발급 직전 재확인에서 걸러진다")
    void 입장_도중_종료되면_토큰_미발급() throws IOException {
        Long meetingId = 1L;
        Meeting active = meeting(meetingId, Instant.now());
        Meeting closed = meeting(meetingId, Instant.now());
        closed.beginEnding(Instant.now());
        closed.end(Instant.now());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(active), Optional.of(closed));
        when(meetingParticipantRepository.findByMeetingId(meetingId)).thenReturn(List.of(
                MeetingParticipant.host(meetingId, 1L),
                MeetingParticipant.participant(meetingId, 2L)));
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of()));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        assertThatThrownBy(() -> meetingJoinService.join(1L, 2L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("정원 10명이 채워진 방에 신규 입장하면 MeetingFullException")
    void 정원_초과() throws IOException {
        stubInvited(1L, Instant.now(), 1L, 2L);

        List<LivekitModels.ParticipantInfo> tenParticipants = List.of(
                participant("101"), participant("102"), participant("103"), participant("104"), participant("105"),
                participant("106"), participant("107"), participant("108"), participant("109"), participant("110"));
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(tenParticipants));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        assertThatThrownBy(() -> meetingJoinService.join(1L, 2L))
                .isInstanceOf(MeetingFullException.class);
    }

    @Test
    @DisplayName("정원 10명이어도 본인이 이미 목록에 있으면 재접속으로 정상 발급")
    void 재접속_정상_발급() throws IOException {
        stubInvited(1L, Instant.now(), 1L, 2L);

        List<LivekitModels.ParticipantInfo> tenParticipants = List.of(
                participant("2"), participant("102"), participant("103"), participant("104"), participant("105"),
                participant("106"), participant("107"), participant("108"), participant("109"), participant("110"));
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(tenParticipants));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        MeetingJoinResult result = meetingJoinService.join(1L, 2L);

        assertThat(result.role()).isEqualTo(ParticipantRole.PARTICIPANT);
        assertThat(result.meetingId()).isEqualTo(1L);
        assertThat(result.livekitUrl()).isEqualTo(LIVEKIT_URL);
    }

    @Test
    @DisplayName("존재하지 않는 룸(404)이면 createRoom(maxParticipants=10) 후 정상 발급")
    void 최초_입장_룸_생성() throws IOException {
        stubInvited(1L, Instant.now(), 1L, 2L);
        Call<List<LivekitModels.ParticipantInfo>> listCall = listParticipantsCall(notFound());
        when(roomServiceClient.listParticipants("1")).thenReturn(listCall);
        Call<LivekitModels.Room> createCall =
                createRoomCall(Response.success(LivekitModels.Room.newBuilder().setName("1").build()));
        when(roomServiceClient.createRoom(eq("1"), eq(null), eq(10), eq(null), eq(null), eq(null), eq(null), eq(null), eq(null)))
                .thenReturn(createCall);

        MeetingJoinResult result = meetingJoinService.join(1L, 1L);

        assertThat(result.role()).isEqualTo(ParticipantRole.HOST);
    }

    @Test
    @DisplayName("createRoom이 실패해도 재조회한 listParticipants가 성공이면 그 결과로 정상 발급(동시 최초 입장)")
    void 동시_최초_입장_재조회로_복구() throws IOException {
        stubInvited(1L, Instant.now(), 1L, 2L);

        Call<List<LivekitModels.ParticipantInfo>> firstCall = listParticipantsCall(notFound());
        Call<List<LivekitModels.ParticipantInfo>> retryCall = listParticipantsCall(ok(List.of()));
        when(roomServiceClient.listParticipants("1")).thenReturn(firstCall, retryCall);
        Call<LivekitModels.Room> createCall =
                createRoomCall(Response.error(409, ResponseBody.create("{}", MediaType.get("application/json"))));
        when(roomServiceClient.createRoom(eq("1"), eq(null), eq(10), eq(null), eq(null), eq(null), eq(null), eq(null), eq(null)))
                .thenReturn(createCall);

        MeetingJoinResult result = meetingJoinService.join(1L, 1L);

        assertThat(result.role()).isEqualTo(ParticipantRole.HOST);
    }

    @Test
    @DisplayName("createRoom 실패 후 재조회도 실패하면 LiveKitCommunicationException")
    void createRoom_실패_재조회도_실패() throws IOException {
        stubInvited(1L, Instant.now(), 1L, 2L);

        Call<List<LivekitModels.ParticipantInfo>> firstCall = listParticipantsCall(notFound());
        Call<List<LivekitModels.ParticipantInfo>> retryCall = listParticipantsCall(
                Response.error(500, ResponseBody.create("{}", MediaType.get("application/json"))));
        when(roomServiceClient.listParticipants("1")).thenReturn(firstCall, retryCall);
        Call<LivekitModels.Room> createCall =
                createRoomCall(Response.error(500, ResponseBody.create("{}", MediaType.get("application/json"))));
        when(roomServiceClient.createRoom(eq("1"), eq(null), eq(10), eq(null), eq(null), eq(null), eq(null), eq(null), eq(null)))
                .thenReturn(createCall);

        assertThatThrownBy(() -> meetingJoinService.join(1L, 1L))
                .isInstanceOf(LiveKitCommunicationException.class);
    }

    @Test
    @DisplayName("listParticipants가 404가 아닌 비정상 응답이면 LiveKitCommunicationException")
    void listParticipants_비정상_응답() throws IOException {
        stubInvited(1L, Instant.now(), 1L, 2L);
        Call<List<LivekitModels.ParticipantInfo>> call =
                listParticipantsCall(Response.error(500, ResponseBody.create("{}", MediaType.get("application/json"))));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        assertThatThrownBy(() -> meetingJoinService.join(1L, 1L))
                .isInstanceOf(LiveKitCommunicationException.class);
    }

    @Test
    @DisplayName("room 이름은 접두어 없이 meetingId 문자열 그대로 전달된다")
    void room_이름_접두어_없음() throws IOException {
        stubInvited(42L, Instant.now(), 1L, 2L);
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of()));
        when(roomServiceClient.listParticipants(anyString())).thenReturn(call);

        meetingJoinService.join(42L, 1L);

        verify(roomServiceClient).listParticipants("42");
    }

    @Test
    @DisplayName("발급된 토큰의 attributes[role] 이 참가자 role 과 일치한다(metadata 아님)")
    void 토큰_role_attributes() throws IOException {
        stubInvited(1L, Instant.now(), 1L, 2L);
        Call<List<LivekitModels.ParticipantInfo>> call = listParticipantsCall(ok(List.of()));
        when(roomServiceClient.listParticipants("1")).thenReturn(call);

        MeetingJoinResult result = meetingJoinService.join(1L, 1L);

        Map<String, Object> claims = decodeJwtPayload(result.accessToken());
        @SuppressWarnings("unchecked")
        Map<String, Object> attributes = (Map<String, Object>) claims.get("attributes");
        assertThat(attributes.get("role")).isEqualTo("HOST");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> decodeJwtPayload(String jwt) throws java.io.IOException {
        String payload = jwt.split("\\.")[1];
        byte[] decoded = Base64.getUrlDecoder().decode(payload);
        return new ObjectMapper().readValue(decoded, Map.class);
    }
}
