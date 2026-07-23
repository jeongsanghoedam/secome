package com.ssafy.secome.global;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "webpush")
public record WebPushProperties(Vapid vapid, @DefaultValue("5") int reminderLeadMinutes) {

    // 재시작해도 고정이어야 하는 VAPID 키페어. 브라우저 구독이 public-key 에 묶인다.
    public record Vapid(String publicKey, String privateKey, String subject) {
    }
}
