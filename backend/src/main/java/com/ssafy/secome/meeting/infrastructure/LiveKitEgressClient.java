package com.ssafy.secome.meeting.infrastructure;

import com.ssafy.secome.meeting.application.RoomRecorder;
import io.livekit.server.EgressServiceClient;
import java.util.Optional;
import livekit.LivekitEgress;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import retrofit2.Response;

/**
 * {@link RoomRecorder} 를 LiveKit Egress 로 구현한다. 오디오 인코딩과 저장소 업로드는 LiveKit 이
 * 한다 — 우리는 "어느 방을, 어디에" 만 알려준다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LiveKitEgressClient implements RoomRecorder {

    // 오디오만 뽑으므로 화면 배치는 의미가 없다.
    private static final String NO_LAYOUT = "";
    private static final boolean AUDIO_ONLY = true;
    private static final String EXTENSION = ".ogg";

    private final EgressServiceClient egressServiceClient;
    private final RecordingStorageProperties storage;

    /** 식별자는 LiveKit 이 부여한 egress ID 다. */
    @Override
    public Optional<String> startAudioRecording(String roomName, String objectPath) {
        try {
            Response<LivekitEgress.EgressInfo> response = egressServiceClient.startRoomCompositeEgress(
                    roomName,
                    fileOutput(objectPath),
                    NO_LAYOUT,
                    null,
                    null,
                    AUDIO_ONLY
            ).execute();

            if (!response.isSuccessful() || response.body() == null) {
                log.error("LiveKit 녹음 시작 실패 room={} code={}", roomName, response.code());
                return Optional.empty();
            }
            return Optional.of(response.body().getEgressId());
        } catch (Exception e) {
            log.error("LiveKit 녹음 시작 예외 room={}", roomName, e);
            return Optional.empty();
        }
    }

    /**
     * 실패해도 그냥 둔다 — 방이 닫히면 LiveKit 이 알아서 끝내고 웹훅을 보내므로, 파일이 세션
     * 경계보다 길어질 뿐 유실되지는 않는다.
     */
    @Override
    public void stopRecording(String egressId) {
        try {
            Response<LivekitEgress.EgressInfo> response = egressServiceClient.stopEgress(egressId).execute();
            // 404 는 이미 끝난 녹음이다. 우리가 할 일이 없다는 뜻이므로 실패가 아니다.
            if (!response.isSuccessful() && response.code() != 404) {
                log.error("LiveKit 녹음 정지 실패 egressId={} code={}", egressId, response.code());
            }
        } catch (Exception e) {
            log.error("LiveKit 녹음 정지 예외 egressId={}", egressId, e);
        }
    }

    private LivekitEgress.EncodedFileOutput fileOutput(String objectPath) {
        return LivekitEgress.EncodedFileOutput.newBuilder()
                .setFileType(LivekitEgress.EncodedFileType.OGG)
                .setFilepath(objectPath + EXTENSION)
                .setS3(s3Upload())
                .build();
    }

    private LivekitEgress.S3Upload s3Upload() {
        return LivekitEgress.S3Upload.newBuilder()
                .setEndpoint(storage.endpoint())
                .setBucket(storage.bucket())
                .setAccessKey(storage.accessKey())
                .setSecret(storage.secretKey())
                .setRegion(storage.region())
                .setForcePathStyle(storage.forcePathStyle())
                .build();
    }
}
