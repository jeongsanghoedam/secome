package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.FinishSessionRecordingService;
import com.ssafy.secome.meeting.infrastructure.LiveKitWebhookVerifier;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * LiveKit 이 녹음 완료를 알려주는 자리.
 *
 * <p><b>서명만 맞으면 무조건 200 </b>, 2xx 가 아니면 LiveKit 이 같은 소식을 계속 다시 보내기 때문이다.
 */
@RestController
@RequiredArgsConstructor
public class LiveKitWebhookController {

    private final LiveKitWebhookVerifier liveKitWebhookVerifier;
    private final FinishSessionRecordingService finishSessionRecordingService;

    /**
     * {@code consumes} 를 제한하지 않는 이유: LiveKit 은 {@code application/webhook+json} 으로
     * 보내므로 기본 매칭에 걸리지 않는다.
     *
     * <p>Authorization 헤더가 없어도 400 이 아니라 검증 실패(401)로 떨어뜨린다. 헤더가 빠진
     * 요청은 형식 오류가 아니라 서명이 없는 요청이다.
     */
    @PostMapping(value = "/webhooks/livekit", consumes = MediaType.ALL_VALUE)
    public ResponseEntity<Void> receive(
            @RequestBody byte[] body,
            @RequestHeader(name = "Authorization", required = false) String authorization
    ) {
        liveKitWebhookVerifier.verify(body, authorization)
                .ifPresent(finishSessionRecordingService::apply);
        return ResponseEntity.ok().build();
    }
}
