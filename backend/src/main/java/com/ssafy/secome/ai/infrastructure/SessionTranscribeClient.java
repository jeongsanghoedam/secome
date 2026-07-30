package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.AudioNotTranscribableException;
import com.ssafy.secome.ai.application.TranscriptionTemporarilyUnavailableException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 세션 STT 호출 경계. {@link AiServerClient} 와 나눈 것은 <b>타임아웃이 다르기 때문</b>이다 —
 * 요약은 사용자 요청 경로라 200초, STT는 스케줄러 스레드라 450초다.
 *
 * <p>여기서 실패를 두 갈래로 가른다. 이 구분이 없으면 25MB 를 넘는 파일을 상한까지 다시
 * 내려받아 올리며 시간과 호출비만 쓴다.
 */
@Component
public class SessionTranscribeClient {

    // 회의가 한국어다. 다국어가 필요해지면 세션 속성으로 뺀다.
    private static final String LANGUAGE = "ko";

    private final RestClient restClient;

    public SessionTranscribeClient(RestClient sessionTranscribeRestClient) {
        this.restClient = sessionTranscribeRestClient;
    }

    public SessionTranscribeResponse sessionTranscribe(String audioUrl) {
        try {
            return restClient.post()
                    .uri("/ai/meetings/session-transcribe")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new SessionTranscribeRequest(audioUrl, LANGUAGE))
                    .retrieve()
                    .body(SessionTranscribeResponse.class);
        } catch (HttpClientErrorException e) {
            // 4xx — 파일이 크거나 형식을 알 수 없다. 다시 불러도 같다.
            throw new AudioNotTranscribableException(e.getResponseBodyAsString(), e);
        } catch (RestClientException e) {
            // 5xx·타임아웃·연결 실패 — 다음번엔 될 수도 있다 (ADR 0010)
            throw new TranscriptionTemporarilyUnavailableException(e.toString(), e);
        }
    }
}
