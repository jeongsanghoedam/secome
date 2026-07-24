package com.ssafy.secome.notification.presentation;

import com.ssafy.secome.notification.application.SubscriptionCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 브라우저 PushSubscription.toJSON() 모양 그대로 받는다: {endpoint, keys:{p256dh, auth}}. */
public record SubscribeRequest(
        @NotBlank String endpoint,
        @NotNull @Valid Keys keys
) {
    public record Keys(@NotBlank String p256dh, @NotBlank String auth) {
    }

    public SubscriptionCommand toCommand(Long memberId) {
        return new SubscriptionCommand(memberId, endpoint, keys.p256dh(), keys.auth());
    }
}
