package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.SessionProgressResult;
import com.ssafy.secome.meeting.application.SessionResult;
import java.time.Instant;

public record SessionProgressResponse(
        Instant serverNow,
        int total,
        Integer currentOrder,
        Integer nextOrder,
        SessionResponse current,
        SessionResponse next
) {

    public static SessionProgressResponse from(SessionProgressResult result) {
        return new SessionProgressResponse(
                result.serverNow(),
                result.total(),
                result.currentOrder(),
                result.nextOrder(),
                nullable(result.current()),
                nullable(result.next()));
    }

    // current·next 가 비는 것은 정상이다 — session-lifecycle.md 의 정상 상태 넷을 보라.
    private static SessionResponse nullable(SessionResult result) {
        return result == null ? null : SessionResponse.from(result);
    }
}
