package com.ssafy.secome.notification.application;

/** 구독 하나에 대한 발송 결과. EXPIRED 면 구독이 죽은 것이라 지워야 한다. */
public enum PushSendResult {
    DELIVERED,
    EXPIRED,
    FAILED
}
