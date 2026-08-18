package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.domain.MeetingUtterance;
import java.time.Instant;

/**
 * 발언 한 줄.
 *
 * <p>발언자를 담지 않는다 — 방 전체 소리를 하나로 섞어 녹음하므로 누가 말했는지 알 수 없다.
 */
public record UtteranceResponse(
        Long utteranceId,
        Long agendaItemId,
        String text,
        Instant startedAt,
        Instant endedAt
) {

    public static UtteranceResponse from(MeetingUtterance utterance) {
        return new UtteranceResponse(
                utterance.id(),
                utterance.sessionId(),
                utterance.text(),
                utterance.spokenAt(),
                utterance.endedAt());
    }
}
