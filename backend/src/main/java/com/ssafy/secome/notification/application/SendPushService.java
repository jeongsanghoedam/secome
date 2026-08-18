package com.ssafy.secome.notification.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.secome.notification.domain.PushSubscription;
import com.ssafy.secome.notification.domain.PushSubscriptionRepository;
import com.ssafy.secome.notification.infrastructure.WebPushSender;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원 목록을 구독으로 풀어 push 를 보낸다. 다른 도메인이 notification 을 부르는 진입점. */
@Slf4j
@Service
@RequiredArgsConstructor
public class SendPushService {

    private final PushSubscriptionRepository repository;
    private final WebPushSender sender;
    private final ObjectMapper objectMapper;

    // ponytail: 발송(네트워크 I/O)을 트랜잭션 안에서 돈다. 회의당 구독 수가 적어 문제 없음.
    //           대량 fan-out 이 되면 발송/정리를 분리한다.
    @Transactional
    public void send(SendPushCommand command) {
        if (command.memberIds() == null || command.memberIds().isEmpty()) {
            return;
        }

        List<PushSubscription> subscriptions = repository.findByMemberIdIn(command.memberIds());
        if (subscriptions.isEmpty()) {
            return;
        }

        byte[] payload = toPayload(command);
        for (PushSubscription subscription : subscriptions) {
            if (sender.send(subscription, payload) == PushSendResult.EXPIRED) {
                repository.delete(subscription); // 죽은 구독은 지운다.
            }
        }
    }

    private byte[] toPayload(SendPushCommand command) {
        try {
            String json = objectMapper.writeValueAsString(
                    new Payload(command.title(), command.body(), command.url()));
            return json.getBytes(StandardCharsets.UTF_8);
        } catch (JsonProcessingException e) {
            throw new PushPayloadSerializationException(command.title(), e);
        }
    }

    // 서비스워커가 push 이벤트에서 이 JSON 을 읽어 showNotification 한다.
    private record Payload(String title, String body, String url) {
    }
}
