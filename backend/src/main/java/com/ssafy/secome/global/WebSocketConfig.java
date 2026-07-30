package com.ssafy.secome.global;

import com.ssafy.secome.auth.presentation.StompAuthInterceptor;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * 실시간 채팅용 STOMP 설정. 클라이언트가 {@code /app/...} 으로 보내면 컨트롤러가 받고,
 * 서버가 {@code /topic/...} 으로 발행하면 브로커가 구독자 전원에게 배달한다.
 *
 * <p>내장 브로커(메모리)라 서버가 여러 대가 되면 방을 나눠 잡은 클라이언트끼리 메시지가 안
 * 닿는다. 지금은 서버 1대라 그대로 두고, 그때 이 한 줄을 외부 브로커로 바꾼다.
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthInterceptor stompAuthInterceptor;

    @Value("${cors.allowed-origins}")   // SecurityConfig 와 같은 프로퍼티를 본다
    private List<String> allowedOrigins;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(allowedOrigins.toArray(String[]::new));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
        // 브로커가 스레드풀로 배달하면 같은 방의 메시지 순서가 뒤집힐 수 있다.
        registry.setPreservePublishOrder(true);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(stompAuthInterceptor);
    }
}
