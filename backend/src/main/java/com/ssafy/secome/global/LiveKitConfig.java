package com.ssafy.secome.global;

import io.livekit.server.EgressServiceClient;
import io.livekit.server.RoomServiceClient;
import io.livekit.server.WebhookReceiver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LiveKitConfig {

    @Bean
    public RoomServiceClient roomServiceClient(
            @Value("${livekit.url}") String url,
            @Value("${livekit.api-key}") String apiKey,
            @Value("${livekit.api-secret}") String apiSecret
    ) {
        return RoomServiceClient.createClient(url, apiKey, apiSecret);
    }

    /** 회의 녹음을 걸고 끊는 데 쓴다. */
    @Bean
    public EgressServiceClient egressServiceClient(
            @Value("${livekit.url}") String url,
            @Value("${livekit.api-key}") String apiKey,
            @Value("${livekit.api-secret}") String apiSecret
    ) {
        return EgressServiceClient.createClient(url, apiKey, apiSecret);
    }

    /** LiveKit 이 보낸 웹훅이 진짜인지 검증한다. */
    @Bean
    public WebhookReceiver webhookReceiver(
            @Value("${livekit.api-key}") String apiKey,
            @Value("${livekit.api-secret}") String apiSecret
    ) {
        return new WebhookReceiver(apiKey, apiSecret);
    }
}
