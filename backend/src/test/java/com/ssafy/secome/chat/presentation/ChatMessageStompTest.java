package com.ssafy.secome.chat.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.auth.infrastructure.JwtProvider;
import com.ssafy.secome.chat.domain.ChatMessageRepository;
import com.ssafy.secome.chat.domain.ChatRoomMember;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * 전송 경로를 실제 연결로 확인한다. 특히 SEND 실패가 두 갈래로 갈라지는 것을 구분해서 본다:
 * 인터셉터 거부는 채널에서 던지므로 <b>연결째 끊기고</b>, 핸들러 안에서 난 예외(멤버십 등)는
 * <b>그 메시지만 버려지고 연결은 유지</b>된다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatMessageStompTest {

    private static final Long CHAT_ROOM_ID = 200L;

    @LocalServerPort
    private int port;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private ChatRoomMemberRepository chatRoomMemberRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    private Long memberId;
    private Long strangerId;

    @BeforeEach
    void 방과_회원_준비() {
        chatMessageRepository.deleteAll();
        memberId = memberOf("oauth-chat-1", "재은", "http://img/1.png");
        strangerId = memberOf("oauth-chat-2", "낯선이", null);
        if (!chatRoomMemberRepository.existsByChatRoomIdAndMemberId(CHAT_ROOM_ID, memberId)) {
            chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(CHAT_ROOM_ID, memberId, null));
        }
    }

    // 같은 컨텍스트를 여러 테스트가 공유한다. 다시 넣으면 (provider, oauth_id) 유니크에 걸린다.
    private Long memberOf(String oauthId, String name, String profileImageUrl) {
        return memberRepository.findByProviderAndOauthId("google", oauthId)
                .orElseGet(() -> memberRepository.save(
                        Member.register("google", oauthId, oauthId + "@test.com", name, profileImageUrl)))
                .getId();
    }

    @Test
    @DisplayName("멤버가 보낸 메시지가 구독자에게 배달되고 발신자 이름이 붙는다")
    void 전송_수신() throws Exception {
        StompSession session = connectAs(memberId);
        FrameQueue frames = subscribed(session);

        session.send("/app/chatrooms/" + CHAT_ROOM_ID, Map.of("content", "안녕하세요"));

        Map<String, Object> received = frames.poll(5000);
        assertThat(received).containsEntry("content", "안녕하세요")
                .containsEntry("senderId", memberId.intValue())
                .containsEntry("senderName", "재은")
                .containsEntry("senderProfileImageUrl", "http://img/1.png");
        // 저장하며 채워진 값이 페이로드에 실려 있는지까지만 잠근다(빈 껍데기 DTO 회귀 방지).
        // save() 시점에 INSERT 가 나가 ID·sentAt 이 채워지므로 커밋 전에 쏴도 non-null 이다 —
        // "커밋 후에만 방송한다"는 SendChatMessageServiceTest.커밋_전_미발송 이 잠근다.
        assertThat(received.get("messageId")).isNotNull();
        assertThat(received.get("sentAt")).isNotNull();
        assertThat(chatMessageRepository.findAll()).hasSize(1);
        session.disconnect();
    }

    @Test
    @DisplayName("빈 내용은 저장되지 않고 연결도 유지된다")
    void 빈_내용_전송() throws Exception {
        StompSession session = connectAs(memberId);
        FrameQueue frames = subscribed(session);

        session.send("/app/chatrooms/" + CHAT_ROOM_ID, Map.of("content", " "));

        assertThat(frames.poll(1000)).isNull();
        assertThat(chatMessageRepository.findAll()).isEmpty();
        assertThat(session.isConnected()).isTrue();
        session.disconnect();
    }

    @Test
    @DisplayName("비멤버의 전송은 메시지만 버려지고 연결은 유지된다 — 핸들러 안에서 난 예외")
    void 비멤버_전송() throws Exception {
        StompSession watcher = connectAs(memberId);
        FrameQueue frames = subscribed(watcher);
        StompSession stranger = connectAs(strangerId);

        stranger.send("/app/chatrooms/" + CHAT_ROOM_ID, Map.of("content", "끼어들기"));

        assertThat(frames.poll(1000)).isNull();
        assertThat(chatMessageRepository.findAll()).isEmpty();
        assertThat(stranger.isConnected()).isTrue();
        stranger.disconnect();
        watcher.disconnect();
    }

    @Test
    @DisplayName("허용 목록 밖 목적지로 보내면 연결째 끊긴다 — 인터셉터가 채널에서 거부")
    void 허용_밖_목적지_전송() throws Exception {
        StompSession session = connectAs(memberId);

        session.send("/app/chatrooms/" + CHAT_ROOM_ID + "/typing", Map.of("content", "입력중"));

        assertThat(disconnected(session)).isTrue();
        assertThat(chatMessageRepository.findAll()).isEmpty();
    }

    private boolean disconnected(StompSession session) throws InterruptedException {
        for (int attempt = 0; attempt < 20 && session.isConnected(); attempt++) {
            TimeUnit.MILLISECONDS.sleep(100);
        }
        return !session.isConnected();
    }

    /**
     * 구독 등록은 비동기고 내장 브로커는 영수증을 주지 않는다. 구독이 실제로 살아날 때까지
     * 더미 프레임을 쏴 보고, 돌아오기 시작하면 큐를 비운 뒤 본 시나리오로 넘어간다.
     */
    private FrameQueue subscribed(StompSession session) throws Exception {
        FrameQueue frames = new FrameQueue();
        String destination = "/topic/chatrooms/" + CHAT_ROOM_ID;
        session.subscribe(destination, frames);
        for (int attempt = 0; attempt < 20; attempt++) {
            messagingTemplate.convertAndSend(destination, Map.of("warmup", true));
            if (frames.pollAny(200) != null) {
                while (frames.pollAny(100) != null) {
                    // 남아 있는 더미 프레임 비우기
                }
                return frames;
            }
        }
        throw new IllegalStateException("구독이 살아나지 않았다");
    }

    private StompSession connectAs(Long memberId) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + jwtProvider.createAccessToken(memberId));

        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), connectHeaders,
                        new StompSessionHandlerAdapter() {
                        })
                .get(5, TimeUnit.SECONDS);
    }

    private static class FrameQueue extends StompSessionHandlerAdapter {

        private final BlockingQueue<Map<String, Object>> frames = new LinkedBlockingQueue<>();

        /** 지각 도착한 더미 프레임은 건너뛴다 — 본 시나리오의 검증이 그걸 잡으면 안 된다. */
        Map<String, Object> poll(long millis) throws InterruptedException {
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
            for (long left = millis; left > 0; left = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime())) {
                Map<String, Object> frame = pollAny(left);
                if (frame == null) {
                    return null;
                }
                if (!frame.containsKey("warmup")) {
                    return frame;
                }
            }
            return null;
        }

        Map<String, Object> pollAny(long millis) throws InterruptedException {
            return frames.poll(millis, TimeUnit.MILLISECONDS);
        }

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return Map.class;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void handleFrame(StompHeaders headers, Object payload) {
            frames.add((Map<String, Object>) payload);
        }
    }
}
