package com.ssafy.secome.ai.application;

import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 다른 도메인이 세션 음성을 글로 옮겨달라고 요청하는 경계.
 *
 * <p>변환기는 무상태다 — 작업 상태를 들고 있지 않고, 결과를 저장하지도 않는다. 응답을 받은 쪽이
 * 저장하지 않으면 그대로 사라진다.
 *
 * <p>재시도할지 확정할지는 부르는 쪽이 정한다. 실패의 두 갈래는 {@link SpeechTranscriber} 참고.
 */
@Service
@RequiredArgsConstructor
public class SessionTranscribeService {

    // 회의가 한국어다. 다국어가 필요해지면 세션 속성으로 뺀다.
    // 이 판단은 정책이라 바깥이 아니라 여기에 둔다.
    private static final String MEETING_LANGUAGE = "ko";

    private final SpeechTranscriber speechTranscriber;

    /** 시각은 오디오 시작 기준 초다. 절대 시각 환산은 부르는 쪽이 한다. */
    public List<TranscribedUtterance> transcribe(URI audioUrl) {
        return speechTranscriber.transcribe(audioUrl, MEETING_LANGUAGE);
    }
}
