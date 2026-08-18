package com.ssafy.secome.meeting.infrastructure;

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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * LiveKit 이 보낸 소식이 진짜인지 확인하고, LiveKit 의 어휘를 우리 어휘로 옮긴다.
 * LiveKit 타입이 이 클래스 밖으로 나가지 않는 것이 이 클래스의 존재 이유다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LiveKitWebhookVerifier {

    private static final String EGRESS_ENDED = "egress_ended";
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private final WebhookReceiver webhookReceiver;

    /**
     * 서명을 검증하고 녹음 완료 소식으로 옮긴다. 우리가 관심 없는 사건이면 비어 있다.
     *
     * <p>서명은 원문 바이트에 대해 계산된다. LiveKit 은 charset 없이 {@code application/webhook+json} 으로 보내므로,
     * 스프링이 문자열로 바꾸게 두면 기본 문자셋에 맡겨져 한글이 든 본문이 통째로 서명 불일치가 된다.
     */
    public Optional<RecordingFinished> verify(byte[] body, String authorization) {
        if (authorization == null || authorization.isBlank()) {
            throw new InvalidWebhookSignatureException("녹음 웹훅에 서명이 없습니다.");
        }

        WebhookEvent event = verifiedEvent(body, authorization);
        if (!EGRESS_ENDED.equals(event.getEvent()) || !event.hasEgressInfo()) {
            return Optional.empty();
        }
        return Optional.of(toRecordingFinished(event.getEgressInfo()));
    }

    private WebhookEvent verifiedEvent(byte[] body, String authorization) {
        try {
            return webhookReceiver.receive(new String(body, StandardCharsets.UTF_8), authorization);
        } catch (Exception e) {
            // 401 은 GlobalExceptionHandler 가 로그로 남기지 않는다. 여기서 안 남기면 기록이 없다.
            // cause 를 실어야 서명 불일치인지 본문 파싱 실패인지 스택트레이스에 드러난다.
            log.warn("녹음 웹훅을 신뢰할 수 없습니다.", e);
            throw new InvalidWebhookSignatureException(e);
        }
    }

    private RecordingFinished toRecordingFinished(EgressInfo info) {
        String egressId = info.getEgressId();

        if (info.getStatus() != EgressStatus.EGRESS_COMPLETE) {
            log.warn("녹음이 정상 종료가 아닙니다. egressId={} status={}", egressId, info.getStatus());
            return RecordingFinished.failed(egressId);
        }
        if (info.getFileResultsCount() == 0) {
            log.warn("녹음이 완료됐지만 파일 정보가 없습니다. egressId={}", egressId);
            return RecordingFinished.failed(egressId);
        }

        FileInfo file = info.getFileResults(0);
        if (file.getFilename().isBlank()) {
            log.warn("녹음 파일 위치가 비어 있습니다. egressId={}", egressId);
            return RecordingFinished.failed(egressId);
        }

        long startedAt = firstNonZero(file.getStartedAt(), info.getStartedAt());
        long endedAt = firstNonZero(file.getEndedAt(), info.getEndedAt());

        if (startedAt == 0 || endedAt == 0) {
            log.warn("실제 녹음 구간을 알 수 없어 실패로 확정합니다. egressId={}", egressId);
            return RecordingFinished.failed(egressId);
        }

        return RecordingFinished.completed(
                egressId, file.getFilename(), toInstant(startedAt), toInstant(endedAt)
        );
    }

    private static long firstNonZero(long preferred, long fallback) {
        return preferred != 0 ? preferred : fallback;
    }

    /** LiveKit 이 주는 시각은 에폭 기준 나노초다. 초로 착각하면 1970 년이 된다. */
    private static Instant toInstant(long nanos) {
        return Instant.ofEpochSecond(nanos / NANOS_PER_SECOND, nanos % NANOS_PER_SECOND);
    }
}
