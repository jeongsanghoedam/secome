package com.ssafy.secome.meeting.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.livekit.server.EgressServiceClient;
import java.io.IOException;
import livekit.LivekitEgress;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import retrofit2.Call;
import retrofit2.Response;

@ExtendWith(MockitoExtension.class)
class LiveKitEgressClientTest {

    private static final String ROOM_NAME = "10";
    private static final String OBJECT_PATH = "meetings/10/sessions/100";
    private static final String EGRESS_ID = "EG_abc";

    @Mock
    private EgressServiceClient egressServiceClient;

    private LiveKitEgressClient liveKitEgressClient;

    @BeforeEach
    void setUp() {
        liveKitEgressClient = new LiveKitEgressClient(
                egressServiceClient,
                new RecordingStorageProperties(
                        "http://minio:9000", "secome-recordings", "key", "secret", "us-east-1", true)
        );
    }

    @SuppressWarnings("unchecked")
    private Call<LivekitEgress.EgressInfo> call(Response<LivekitEgress.EgressInfo> response) throws IOException {
        Call<LivekitEgress.EgressInfo> call = mock(Call.class);
        when(call.execute()).thenReturn(response);
        return call;
    }

    @SuppressWarnings("unchecked")
    private Call<LivekitEgress.EgressInfo> brokenCall() throws IOException {
        Call<LivekitEgress.EgressInfo> call = mock(Call.class);
        when(call.execute()).thenThrow(new IOException("연결 끊김"));
        return call;
    }

    private Response<LivekitEgress.EgressInfo> started() {
        return Response.success(LivekitEgress.EgressInfo.newBuilder().setEgressId(EGRESS_ID).build());
    }

    private Response<LivekitEgress.EgressInfo> error(int code) {
        return Response.error(code, ResponseBody.create("{}", MediaType.get("application/json")));
    }

    private void stubStart(Call<LivekitEgress.EgressInfo> call) {
        when(egressServiceClient.startRoomCompositeEgress(
                anyString(),
                any(LivekitEgress.EncodedFileOutput.class),
                anyString(),
                any(),
                any(),
                anyBoolean()
        )).thenReturn(call);
    }

    private LivekitEgress.EncodedFileOutput capturedOutput() {
        ArgumentCaptor<LivekitEgress.EncodedFileOutput> output =
                ArgumentCaptor.forClass(LivekitEgress.EncodedFileOutput.class);
        verify(egressServiceClient).startRoomCompositeEgress(
                anyString(), output.capture(), anyString(), any(), any(), anyBoolean());
        return output.getValue();
    }

    @Test
    @DisplayName("녹음을 걸면 LiveKit 이 준 식별자를 돌려준다")
    void 시작_성공() throws IOException {
        stubStart(call(started()));

        assertThat(liveKitEgressClient.startAudioRecording(ROOM_NAME, OBJECT_PATH))
                .contains(EGRESS_ID);
    }

    @Test
    @DisplayName("요청한 방의 소리를 오디오만 녹음한다")
    void 방과_오디오만() throws IOException {
        stubStart(call(started()));

        liveKitEgressClient.startAudioRecording(ROOM_NAME, OBJECT_PATH);

        ArgumentCaptor<String> roomName = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Boolean> audioOnly = ArgumentCaptor.forClass(Boolean.class);
        verify(egressServiceClient).startRoomCompositeEgress(
                roomName.capture(),
                any(LivekitEgress.EncodedFileOutput.class),
                anyString(),
                any(),
                any(),
                audioOnly.capture());
        assertThat(roomName.getValue()).isEqualTo(ROOM_NAME);
        assertThat(audioOnly.getValue()).isTrue();
    }

    @Test
    @DisplayName("경로에 코덱에 맞는 확장자를 붙여 저장한다 — 부르는 쪽은 포맷을 모른다")
    void 확장자를_붙인다() throws IOException {
        stubStart(call(started()));

        liveKitEgressClient.startAudioRecording(ROOM_NAME, OBJECT_PATH);

        LivekitEgress.EncodedFileOutput output = capturedOutput();
        assertThat(output.getFilepath()).isEqualTo(OBJECT_PATH + ".ogg");
        assertThat(output.getFileType()).isEqualTo(LivekitEgress.EncodedFileType.OGG);
    }

    @Test
    @DisplayName("설정한 저장소로 올리게 한다")
    void 저장소를_알려준다() throws IOException {
        stubStart(call(started()));

        liveKitEgressClient.startAudioRecording(ROOM_NAME, OBJECT_PATH);

        LivekitEgress.S3Upload s3 = capturedOutput().getS3();
        assertThat(s3.getEndpoint()).isEqualTo("http://minio:9000");
        assertThat(s3.getBucket()).isEqualTo("secome-recordings");
        assertThat(s3.getForcePathStyle()).isTrue();
    }

    @Test
    @DisplayName("LiveKit 이 거부하면 예외 대신 빈 값을 준다")
    void 시작_거부() throws IOException {
        stubStart(call(error(500)));

        assertThat(liveKitEgressClient.startAudioRecording(ROOM_NAME, OBJECT_PATH)).isEmpty();
    }

    @Test
    @DisplayName("통신이 끊겨도 예외 대신 빈 값을 준다")
    void 시작_통신_끊김() throws IOException {
        stubStart(brokenCall());

        assertThat(liveKitEgressClient.startAudioRecording(ROOM_NAME, OBJECT_PATH)).isEmpty();
    }

    @Test
    @DisplayName("녹음을 끊는다")
    void 정지_성공() throws IOException {
        Call<LivekitEgress.EgressInfo> stopCall = call(started());
        when(egressServiceClient.stopEgress(EGRESS_ID)).thenReturn(stopCall);

        assertThatNoException().isThrownBy(() -> liveKitEgressClient.stopRecording(EGRESS_ID));
    }

    @Test
    @DisplayName("이미 끝난 녹음을 끊어도(404) 조용히 넘어간다")
    void 정지_404() throws IOException {
        Call<LivekitEgress.EgressInfo> stopCall = call(error(404));
        when(egressServiceClient.stopEgress(EGRESS_ID)).thenReturn(stopCall);

        assertThatNoException().isThrownBy(() -> liveKitEgressClient.stopRecording(EGRESS_ID));
    }

    @Test
    @DisplayName("정지에 실패해도 예외를 내보내지 않는다")
    void 정지_실패() throws IOException {
        Call<LivekitEgress.EgressInfo> stopCall = brokenCall();
        when(egressServiceClient.stopEgress(EGRESS_ID)).thenReturn(stopCall);

        assertThatNoException().isThrownBy(() -> liveKitEgressClient.stopRecording(EGRESS_ID));
    }
}
