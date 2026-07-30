package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionStatus;
import java.time.Instant;
import java.util.List;

/**
 * 회의 중간에 들어온 참가자가 "지금 무슨 안건인지"를 한 번에 알기 위한 응답.
 *
 * <p>{@code current} 가 없는 것은 오류가 아니다 — 세션 사이 공백, 첫 세션 시작 전, 계획이 아예 없음,
 * 전부 끝남이 모두 정상 상태다. 넷은 {@code next} 와 {@code total} 의 조합으로 구분된다.
 *
 * <p>{@code serverNow} 는 클라이언트가 시계 오차를 보정하라고 준다. 이게 없으면 사용자 PC 시계가
 * 밀려 있을 때 경과 시간이 음수로 찍힌다.
 */
public record SessionProgressResult(
        Instant serverNow,
        int total,
        Integer currentOrder,
        SessionResult current,
        SessionResult next
) {

    public static SessionProgressResult of(List<Session> orderedSessions, Instant serverNow) {
        int currentIndex = firstIndexOf(orderedSessions, SessionStatus.IN_PROGRESS);
        int nextIndex = firstIndexOf(orderedSessions, SessionStatus.NOT_STARTED);
        return new SessionProgressResult(
                serverNow,
                orderedSessions.size(),
                currentIndex < 0 ? null : currentIndex + 1,
                resultAt(orderedSessions, currentIndex),
                resultAt(orderedSessions, nextIndex)
        );
    }

    // 두 세션이 동시에 IN_PROGRESS 인 상태는 시작 순서 규칙이 막지만 DB 제약은 아니다.
    // 조회가 그것 때문에 실패할 이유는 없으므로 계획상 앞선 것을 현재로 본다.
    private static int firstIndexOf(List<Session> sessions, SessionStatus status) {
        for (int i = 0; i < sessions.size(); i++) {
            if (sessions.get(i).getStatus() == status) {
                return i;
            }
        }
        return -1;
    }

    private static SessionResult resultAt(List<Session> sessions, int index) {
        return index < 0 ? null : SessionResult.from(sessions.get(index));
    }
}
