package com.ssafy.secome.global;

import com.ssafy.secome.auth.presentation.StompAuthInterceptor;
import com.ssafy.secome.chat.presentation.ChatDestinationInterceptor;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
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

    /**
     * 하트비트 tick 전용. {@code @EnableWebSocketMessageBroker} 가 만드는
     * {@code messageBrokerTaskScheduler} 를 주입해 쓰면 순환 참조다 — 그 빈을 만드는 설정
     * 클래스가 우리 configurer 를 요구한다. 자기 config 의 {@code @Bean} 을 부르는 건 순환이 아니다.
     */
    @Bean
    public ThreadPoolTaskScheduler wsHeartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("ws-heartbeat-");
        return scheduler;
    }

    /**
     * {@code @Scheduled} 전용. 이름이 반드시 {@code taskScheduler} 여야 한다 — 위 빈 때문에
     * {@code TaskScheduler} 타입 조회가 모호해지면 Spring 이 이 이름으로 해소한다. 이 빈이 없으면
     * {@code @Scheduled} 가 스레드 1개짜리 로컬 스케줄러로 떨어져, 수 분 걸리는 STT 변환이
     * 회의 알림 잡을 막는다.
     */
    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);   // 회의 알림 + STT
        scheduler.setThreadNamePrefix("scheduling-");
        return scheduler;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic")
                // 서버↔클라이언트 10초 하트비트. 없으면 곱게 끊지 못한 연결(절전·네트워크 단절)이
                // TCP 타임아웃까지 살아 있는 것으로 남아 온라인 표시가 유령을 보여준다.
                // setTaskScheduler 호출 자체가 하트비트 스위치다 — 스케줄러가 없으면 값이 0,0(꺼짐).
                .setHeartbeatValue(new long[] {10_000, 10_000})
                .setTaskScheduler(wsHeartbeatScheduler());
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
