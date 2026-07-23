package com.ssafy.secome.notification.infrastructure;

import com.ssafy.secome.notification.application.PushSendResult;
import com.ssafy.secome.notification.domain.PushSubscription;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.apache.http.HttpResponse;
import org.springframework.stereotype.Component;

/** 구독 하나에 실제 push 를 쏘는 바깥 연결. VAPID 서명·페이로드 암호화는 PushService 가 한다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebPushSender {

    private final PushService pushService;

    public PushSendResult send(PushSubscription subscription, byte[] payload) {
        try {
            Notification notification = new Notification(
                    subscription.getEndpoint(), subscription.getP256dh(), subscription.getAuth(), payload);
            HttpResponse response = pushService.send(notification);
            int status = response.getStatusLine().getStatusCode();
            // 201/200 성공. 404/410 은 구독이 죽은 것(브라우저가 구독 해제).
            if (status == 201 || status == 200) {
                return PushSendResult.DELIVERED;
            }
            if (status == 404 || status == 410) {
                return PushSendResult.EXPIRED;
            }
            log.warn("Web push 발송 실패 status={} endpoint={}", status, subscription.getEndpoint());
            return PushSendResult.FAILED;
        } catch (Exception e) {
            log.warn("Web push 발송 예외 endpoint={}", subscription.getEndpoint(), e);
            return PushSendResult.FAILED;
        }
    }
}
