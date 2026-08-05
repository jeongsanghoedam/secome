package com.ssafy.secome.ai.domain;

import java.time.Duration;

/**
 * 이 호출을 허용할지, 막는다면 언제 다시 오면 되는지.
 *
 * <p>둘을 한 번에 돌려주는 이유는 원자성이다. "막혔다" 와 "언제 풀린다" 를 따로 물으면 그 사이에
 * 윈도가 넘어가서 서로 맞지 않는 답이 나온다 — 이미 풀린 한도에 대고 60 초를 기다리라고 한다.
 */
public record AiCallDecision(boolean allowed, Duration retryAfter) {

    public static AiCallDecision allow() {
        return new AiCallDecision(true, Duration.ZERO);
    }

    public static AiCallDecision blockFor(Duration retryAfter) {
        return new AiCallDecision(false, retryAfter);
    }

    public boolean blocked() {
        return !allowed;
    }
}
