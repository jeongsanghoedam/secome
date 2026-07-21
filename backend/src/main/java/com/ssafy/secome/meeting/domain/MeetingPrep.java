package com.ssafy.secome.meeting.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;

/**
 * 회의 사전 준비. 아젠다(Session 목록)와 연관 문서를 담고 준비 규칙을 검증하는 순수 도메인 객체.
 * JPA 에 의존하지 않는다 — 저장 상태는 meetingId 를 든 Session 행과 연관 문서 행으로 흩어진다.
 */
@Getter
public class MeetingPrep {

    private final List<Session> sessions;
    private final Set<Long> referenceDocumentIds;

    private MeetingPrep(List<Session> sessions, Set<Long> referenceDocumentIds) {
        this.sessions = sessions;
        this.referenceDocumentIds = referenceDocumentIds;
    }

    public static MeetingPrep of(List<Session> sessions, Set<Long> referenceDocumentIds) {
        if (sessions == null || sessions.isEmpty()) {
            throw new IllegalArgumentException("아젠다는 최소 1개의 토픽이 필요합니다.");
        }
        // TODO: 문서 아카이브 연동 시 referenceDocumentIds 의 실재 여부를 검증한다. 현재는 그대로 저장한다.
        Set<Long> documentIds = referenceDocumentIds == null
                ? new LinkedHashSet<>()
                : new LinkedHashSet<>(referenceDocumentIds);

        return new MeetingPrep(new ArrayList<>(sessions), documentIds);
    }

    public long totalDurationMinutes() {
        long total = 0;
        for (Session session : sessions) {
            total += session.getDurationMinutes();
        }
        return total;
    }
}
