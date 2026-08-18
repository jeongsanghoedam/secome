package com.ssafy.secome.ai.infrastructure;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

// gpt-5 계열 응답이 최대 180초 걸려서(ai/docs/API.md 1.2), 기본 타임아웃보다
// 넉넉히 잡아야 백엔드가 먼저 끊지 않는다. RestClientCustomizer로 등록해두면
// 주입되는 모든 RestClient.Builder에 자동 적용된다 — AiServerClient가 직접
// 타임아웃을 설정하지 않는 이유는 그래야 테스트에서 MockRestServiceServer로
// 바인딩한 builder를 그대로 넘길 수 있어서다.
@Configuration
public class AiRestClientConfig {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(200);

    // STT는 ai 서버 안에서 다운로드 120초(transcribe.py) + 변환 300초(llm/client.py)라
    // 최악 420초다. 위 200초로는 백엔드가 먼저 끊는다.
    private static final Duration STT_READ_TIMEOUT = Duration.ofSeconds(450);

    // 어시스턴트는 실측 평균 2.8초·최대 4.9초다(ai/docs/API.md 4.1). 200초를 물려받으면 AI 서버가
    // 멈췄을 때 사용자 요청 스레드를 200초씩 잡는데, 그 풀은 모든 API가 함께 쓴다.
    //
    // 다만 첫 질문은 예외다 — AI 서버가 검색 직전에 바뀐 문서를 다시 임베딩하고(rag/retrieval.py),
    // 그 비용이 문서 건수에 선형이라 문서가 많이 쌓인 뒤라면 이 30초를 넘길 수 있다. 실측 후
    // 조정하거나, 문서 저장 쪽에서 미리 한 번 데우는 방법이 있다 (ADR 0014).
    private static final Duration ASSISTANT_READ_TIMEOUT = Duration.ofSeconds(30);

    @Bean
    RestClientCustomizer aiServerTimeoutCustomizer() {
        ClientHttpRequestFactory factory = requestFactory(READ_TIMEOUT);
        return builder -> builder.requestFactory(factory);
    }

    /**
     * STT 전용 클라이언트. 위 타임아웃을 전역으로 450초까지 올리지 않는 이유는 두 경로의 인내심이
     * 달라야 하기 때문이다 — STT는 스케줄러 스레드에서 돌아 오래 매달려도 사용자에게 직접 영향이
     * 없지만, 요약(finalize/finalSummary)은 회의 종료 시 사용자 요청 경로다. 거기까지 늘리면
     * GMS가 먹통일 때 요청 스레드를 7분 넘게 붙잡는다.
     *
     * <p>Builder가 아니라 다 지은 RestClient를 빈으로 두는 이유는, 여기서 requestFactory를
     * 덮어쓰면 테스트가 MockRestServiceServer로 바인딩해 둔 factory가 지워지기 때문이다.
     * 테스트는 자기가 만든 RestClient를 그대로 넣는다.
     */
    @Bean
    RestClient sessionTranscribeRestClient(
            RestClient.Builder builder, @Value("${ai.base-url}") String baseUrl) {
        return builder.baseUrl(baseUrl)
                .requestFactory(requestFactory(STT_READ_TIMEOUT))
                .build();
    }

    /**
     * 어시스턴트 전용 클라이언트. {@code sessionTranscribeRestClient} 와 같은 이유로 Builder 가
     * 아니라 다 지은 {@link RestClient} 를 빈으로 둔다 — 테스트가 자기가 만든 것을 그대로 넣는다.
     */
    @Bean
    RestClient projectAssistantRestClient(
            RestClient.Builder builder, @Value("${ai.base-url}") String baseUrl) {
        return builder.baseUrl(baseUrl)
                .requestFactory(requestFactory(ASSISTANT_READ_TIMEOUT))
                .build();
    }

    private static ClientHttpRequestFactory requestFactory(Duration readTimeout) {
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(CONNECT_TIMEOUT)
                .withReadTimeout(readTimeout);
        return ClientHttpRequestFactoryBuilder.detect().build(settings);
    }
}
