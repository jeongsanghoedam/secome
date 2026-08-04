package com.ssafy.secome.ai.application;

import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 다른 도메인에서 세션 음성을 Text로 옮겨달라고 요청하는 경계.
 *
 * <p>stateless하게 동작하여 응답 수신 후 저장하지 않으면 사라진다.
 * <p>재시도할지 확정할지는 부르는 쪽이 정한다. 실패의 두 갈래는 {@link SpeechTranscriber} 참고.
 */
@Service
@RequiredArgsConstructor
public class SessionTranscribeService {

    private static final String MEETING_LANGUAGE = "ko";

    private final SpeechTranscriber speechTranscriber;

    /** 시각은 오디오 시작 기준 초다. 절대 시각 환산은 부르는 쪽이 한다. */
    public List<TranscribedUtterance> transcribe(URI audioUrl) {
        return speechTranscriber.transcribe(audioUrl, MEETING_LANGUAGE);
    }
}
