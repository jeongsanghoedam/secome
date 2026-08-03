package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingTranscriptStatus;
import com.ssafy.secome.meeting.domain.MeetingUtterance;
import java.util.List;

/**
 * 대화 로그 한 페이지.
 *
 * <p>{@code status} 는 회의 전체 기준이고 {@code utterances} 는 지금 조회할 수 있는 것 전부다.
 * 둘이 어긋날 수 있다 — 다섯 세션 중 넷이 끝났으면 상태는 {@code PROCESSING} 이면서 발화는
 * 내려간다. 있는 것을 감추지 않기 위해서다.
 */
public record MeetingTranscriptResult(
        MeetingTranscriptStatus status,
        List<MeetingUtterance> utterances,
        Long nextCursor,
        boolean hasNext
) {}
