package com.ssafy.secome.global;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.secome.auth.infrastructure.JwtProvider;
import com.ssafy.secome.chat.domain.ChatRoomMember;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import java.lang.reflect.Type;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * 핸드셰이크가 Spring Security 에 막히지 않는지, CONNECT 프레임의 인증이 실제 연결에서
 * 걸리는지 확인한다 — 설정만으로 조용히 깨지는 부분이라 수동 Postman 확인 대신 여기 남긴다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketConnectionTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private ChatRoomMemberRepository chatRoomMemberRepository;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Test
    @DisplayName("유효한 access 토큰으로 STOMP CONNECT 하면 연결된다")
    void 연결_성공() throws Exception {
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + jwtProvider.createAccessToken(10L));

        StompSession session = connect(connectHeaders);

        assertThat(session.isConnected()).isTrue();
        session.disconnect();
    }

    @Test
    @DisplayName("토큰 없이 CONNECT 하면 연결이 거부된다")
    void 토큰_없이_연결_거부() {
        assertThatThrownBy(() -> connect(new StompHeaders()))
                .isInstanceOf(ExecutionException.class);
    }

    /** 가드가 실제로 배선됐는지, 멤버의 정상 구독을 막지 않는지 확인한다. */
    @Test
    @DisplayName("멤버는 자기 방을 구독하고 메시지를 받는다")
    void 멤버_구독() throws Exception {
        chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(100L, 20L));
        StompSession session = connectAs(20L);
        MessageCapturingHandler handler = new MessageCapturingHandler();
        session.subscribe("/topic/chatrooms/100", handler);

        assertThat(delivered("/topic/chatrooms/100", handler)).isTrue();
        session.disconnect();
    }

    /**
     * 거부된 SUBSCRIBE 는 ERROR 프레임 없이 조용히 버려진다(§5-5). 그래서 "구독이 안 됐다"를
     * 클라이언트가 알 방법이 없고, 확인할 수 있는 건 메시지가 안 온다는 사실뿐이다.
     */
    @Test
    @DisplayName("비멤버는 방을 구독해도 메시지를 받지 못한다 — 도청 차단")
    void 비멤버_구독_거부() throws Exception {
        StompSession session = connectAs(21L);
        MessageCapturingHandler handler = new MessageCapturingHandler();
        session.subscribe("/topic/chatrooms/101", handler);

        assertThat(delivered("/topic/chatrooms/101", handler)).isFalse();
        // 거부된 프레임은 연결째 끊긴다. 이미 닫힌 세션이라 disconnect() 를 부르면 예외다.
        assertThat(session.isConnected()).isFalse();
    }

    /**
     * 구독 등록은 비동기고 내장 브로커는 SUBSCRIBE 에 영수증을 주지 않는다. 그래서 한 번
     * 발행하고 기다리면 멀쩡한 구독도 타이밍에 따라 놓친다 — 배달될 때까지 다시 발행한다.
     */
    private boolean delivered(String destination, MessageCapturingHandler handler) throws InterruptedException {
        for (int attempt = 0; attempt < 10; attempt++) {
            messagingTemplate.convertAndSend(destination, "안녕");
            if (handler.received()) {
                return true;
            }
        }
        return false;
    }

    private StompSession connectAs(Long memberId) throws Exception {
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + jwtProvider.createAccessToken(memberId));
        return connect(connectHeaders);
    }

    private StompSession connect(StompHeaders connectHeaders) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new StringMessageConverter());

        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), connectHeaders,
                        new StompSessionHandlerAdapter() {
                        })
                .get(5, TimeUnit.SECONDS);
    }

    private static class MessageCapturingHandler extends StompSessionHandlerAdapter {

        private final CountDownLatch latch = new CountDownLatch(1);

        boolean received() throws InterruptedException {
            return latch.await(200, TimeUnit.MILLISECONDS);
        }

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return String.class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            latch.countDown();
        }
    }
}
