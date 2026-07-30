package com.ssafy.secome.ai.application;

import com.ssafy.secome.ai.infrastructure.SessionTranscribeClient;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 다른 도메인이 세션 음성을 글로 옮겨달라고 요청하는 경계.
 *
 * <p>{@code ai} 서버는 무상태 변환기다 — 작업 상태를 들고 있지 않고, 결과를 저장하지도 않는다.
 * 응답을 받은 쪽이 저장하지 않으면 그대로 사라진다.
 *
 * <p>실패는 {@link AudioNotTranscribableException}(다시 해도 같다)과
 * {@link TranscriptionTemporarilyUnavailableException}(다시 하면 될 수도 있다) 둘로만 나온다.
 * 재시도할지 확정할지는 부르는 쪽이 정한다.
 */
@Service
@RequiredArgsConstructor
public class SessionTranscribeService {

    private final SessionTranscribeClient sessionTranscribeClient;

    /** 시각은 오디오 시작 기준 초다. 절대 시각 환산은 부르는 쪽이 한다. */
    public List<TranscribedUtterance> transcribe(URI audioUrl) {
        return sessionTranscribeClient.sessionTranscribe(audioUrl.toString()).utterances();
    }
}
