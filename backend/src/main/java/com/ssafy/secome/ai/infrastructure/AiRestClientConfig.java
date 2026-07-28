package com.ssafy.secome.ai.infrastructure;

import java.time.Duration;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;

// gpt-5 계열 응답이 최대 180초 걸려서(ai/docs/API.md 1.2), 기본 타임아웃보다
// 넉넉히 잡아야 백엔드가 먼저 끊지 않는다. RestClientCustomizer로 등록해두면
// 주입되는 모든 RestClient.Builder에 자동 적용된다 — AiServerClient가 직접
// 타임아웃을 설정하지 않는 이유는 그래야 테스트에서 MockRestServiceServer로
// 바인딩한 builder를 그대로 넘길 수 있어서다.
@Configuration
public class AiRestClientConfig {

    @Bean
    RestClientCustomizer aiServerTimeoutCustomizer() {
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(Duration.ofSeconds(5))
                .withReadTimeout(Duration.ofSeconds(200));
        ClientHttpRequestFactory factory = ClientHttpRequestFactoryBuilder.detect().build(settings);
        return builder -> builder.requestFactory(factory);
    }
}
