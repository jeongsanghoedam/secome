package com.ssafy.secome.meeting.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.ssafy.secome.meeting.application.InvalidWebhookSignatureException;
import com.ssafy.secome.meeting.application.RecordingFinished;
import io.livekit.server.WebhookReceiver;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import livekit.LivekitEgress.EgressInfo;
import livekit.LivekitEgress.EgressStatus;
import livekit.LivekitEgress.FileInfo;
import livekit.LivekitWebhook.WebhookEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LiveKitWebhookVerifierTest {

    private static final String EGRESS_ID = "EG_abc";
    private static final String OBJECT_KEY = "meetings/10/sessions/100.ogg";
    private static final String AUTH = "signed-token";
    private static final byte[] BODY = "{}".getBytes(StandardCharsets.UTF_8);

    // LiveKit 이 주는 시각은 에폭 나노초다. 초로 착각하면 1970 년이 된다.
    // 끝 시각에 소수점을 둬서 나머지 처리까지 검증한다.
    private static final Instant STARTED = Instant.parse("2026-07-29T10:00:00Z");
    private static final Instant ENDED = Instant.parse("2026-07-29T10:12:34.500Z");
    private static final long STARTED_NANOS = toEpochNanos(STARTED);
    private static final long ENDED_NANOS = toEpochNanos(ENDED);

    private static long toEpochNanos(Instant instant) {
        return instant.getEpochSecond() * 1_000_000_000L + instant.getNano();
    }

    @Mock
    private WebhookReceiver webhookReceiver;

    @InjectMocks
    private LiveKitWebhookVerifier liveKitWebhookVerifier;

    private void given(WebhookEvent event) {
        when(webhookReceiver.receive(anyString(), anyString())).thenReturn(event);
    }

    private WebhookEvent egressEnded(EgressInfo info) {
        return WebhookEvent.newBuilder().setEvent("egress_ended").setEgressInfo(info).build();
    }

    private EgressInfo.Builder completeEgress() {
        return EgressInfo.newBuilder()
                .setEgressId(EGRESS_ID)
                .setStatus(EgressStatus.EGRESS_COMPLETE);
    }

    private FileInfo file(long startedAt, long endedAt) {
        return FileInfo.newBuilder()
                .setFilename(OBJECT_KEY)
                .setStartedAt(startedAt)
                .setEndedAt(endedAt)
                .build();
    }

    @Test
    @DisplayName("정상 종료된 녹음은 파일 위치와 나노초 시각을 옮겨 담는다")
    void 완료를_옮겨_담는다() {
        given(egressEnded(completeEgress().addFileResults(file(STARTED_NANOS, ENDED_NANOS)).build()));

        RecordingFinished finished = liveKitWebhookVerifier.verify(BODY, AUTH).orElseThrow();

        assertThat(finished.succeeded()).isTrue();
        assertThat(finished.egressId()).isEqualTo(EGRESS_ID);
        assertThat(finished.objectKey()).isEqualTo(OBJECT_KEY);
        assertThat(finished.startedAt()).isEqualTo(STARTED);
        assertThat(finished.endedAt()).isEqualTo(ENDED);
    }

    @Test
    @DisplayName("파일 단위 구간이 비어 있으면 egress 전체 구간으로 대신한다")
    void 파일_구간이_비면_egress_구간을_쓴다() {
        given(egressEnded(completeEgress()
                .setStartedAt(STARTED_NANOS)
                .setEndedAt(ENDED_NANOS)
                .addFileResults(file(0, 0))
                .build()));

        RecordingFinished finished = liveKitWebhookVerifier.verify(BODY, AUTH).orElseThrow();

        assertThat(finished.succeeded()).isTrue();
        assertThat(finished.startedAt()).isEqualTo(STARTED);
    }

    @Test
    @DisplayName("실제 녹음 구간을 어디서도 알 수 없으면 실패로 확정한다")
    void 구간을_모르면_실패다() {
        given(egressEnded(completeEgress().addFileResults(file(0, 0)).build()));

        RecordingFinished finished = liveKitWebhookVerifier.verify(BODY, AUTH).orElseThrow();

        assertThat(finished.succeeded()).isFalse();
        assertThat(finished.egressId()).isEqualTo(EGRESS_ID);
    }

    @Test
    @DisplayName("EGRESS_COMPLETE 가 아니면 파일이 남았어도 실패로 본다")
    void 정상_종료가_아니면_실패다() {
        given(egressEnded(EgressInfo.newBuilder()
                .setEgressId(EGRESS_ID)
                .setStatus(EgressStatus.EGRESS_LIMIT_REACHED)
                .addFileResults(file(STARTED_NANOS, ENDED_NANOS))
                .build()));

        assertThat(liveKitWebhookVerifier.verify(BODY, AUTH).orElseThrow().succeeded()).isFalse();
    }

    @Test
    @DisplayName("완료됐다면서 파일 정보가 없으면 실패로 확정한다")
    void 파일이_없으면_실패다() {
        given(egressEnded(completeEgress().build()));

        assertThat(liveKitWebhookVerifier.verify(BODY, AUTH).orElseThrow().succeeded()).isFalse();
    }

    @Test
    @DisplayName("녹음 종료가 아닌 사건은 관심 대상이 아니다")
    void 다른_사건은_넘긴다() {
        given(WebhookEvent.newBuilder().setEvent("room_started").build());

        assertThat(liveKitWebhookVerifier.verify(BODY, AUTH)).isEmpty();
    }

    @Test
    @DisplayName("서명이 맞지 않으면 검증 실패로 올린다")
    void 서명이_틀리면_예외다() {
        when(webhookReceiver.receive(anyString(), anyString()))
                .thenThrow(new RuntimeException("invalid signature"));

        assertThatThrownBy(() -> liveKitWebhookVerifier.verify(BODY, AUTH))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    @DisplayName("Authorization 헤더가 없으면 형식 오류가 아니라 검증 실패다")
    void 서명이_없으면_예외다() {
        assertThatThrownBy(() -> liveKitWebhookVerifier.verify(BODY, null))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }
}
