package com.ssafy.secome.global;

import com.ssafy.secome.auth.presentation.StompAuthInterceptor;
import com.ssafy.secome.chat.presentation.ChatDestinationInterceptor;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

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
    private final ChatDestinationInterceptor chatDestinationInterceptor;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    @Value("${cors.allowed-origins}")   // SecurityConfig 와 같은 프로퍼티를 본다
    private List<String> allowedOrigins;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(allowedOrigins.toArray(String[]::new));
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registry) {
        // 강퇴·탈퇴 시 세션을 찾아 끊을 수 있도록 열림/닫힘을 레지스트리에 알린다.
        registry.addDecoratorFactory(webSocketSessionRegistry.decoratorFactory());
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
        // 인증 → 인가 순서. CONNECT 이후 프레임의 사용자는 Spring 이 인터셉터 실행 전에
        // 세션에서 붙여주므로 지금은 순서를 뒤집어도 동작하지만, 읽는 순서를 실제 순서와
        // 맞춰 둔다 — 인증 결과를 같은 프레임에서 읽어야 할 일이 생기면 그때 진짜 제약이 된다.
        registration.interceptors(stompAuthInterceptor, chatDestinationInterceptor);
    }
}
