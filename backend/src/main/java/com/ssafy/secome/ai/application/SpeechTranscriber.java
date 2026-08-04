package com.ssafy.secome.ai.application;

import java.net.URI;
import java.util.List;

/**
 * 말소리를 글로 옮긴다.
 *
 * <p>구현이 하나뿐인데도 인터페이스를 두는 것은 <b>의존 방향을 뒤집기 위해서</b>다. 이것이 없으면
 * {@code application} 이 {@code infrastructure} 를 import 하게 되어, 의존이 안쪽으로만 흐른다는
 * 규칙이 깨진다. 자세한 근거는 {@code docs/adr/0013-outbound-port-for-external-systems.md} 참고.
 *
 * <p>실패는 두 가지로만 알린다. 부르는 쪽이 HTTP 상태 같은 바깥 사정을 다시 들여다보지 않고
 * 재시도 여부를 정할 수 있어야 하기 때문이다.
 *
 * <ul>
 *   <li>{@link AudioNotTranscribableException} — 다시 해도 같다
 *   <li>{@link TranscriptionTemporarilyUnavailableException} — 다시 하면 될 수도 있다
 * </ul>
 */
public interface SpeechTranscriber {

    /**
     * 돌려주는 시각은 <b>오디오 시작 기준 초</b>다. 절대 시각 환산은 부르는 쪽 몫이다 — 옮기는
     * 쪽은 녹음이 언제 시작됐는지 알 필요가 없다.
     *
     * @param audioUrl 밖에서 내려받을 수 있는 주소. 만료되기 전에 쓰여야 한다
     * @param language 알아들을 언어
     */
    List<TranscribedUtterance> transcribe(URI audioUrl, String language);
}
