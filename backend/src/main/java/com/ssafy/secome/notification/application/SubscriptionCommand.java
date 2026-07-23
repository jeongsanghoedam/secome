package com.ssafy.secome.notification.application;

public record SubscriptionCommand(Long memberId, String endpoint, String p256dh, String auth) {
}
