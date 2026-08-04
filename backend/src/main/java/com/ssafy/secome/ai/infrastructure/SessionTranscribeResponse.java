package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.TranscribedUtterance;
import java.util.List;

// POST /ai/meetings/session-transcribe 응답. utterances 가 빈 배열이어도 200 이다 —
// 아무도 말하지 않은 세션은 정상이다.
public record SessionTranscribeResponse(List<TranscribedUtterance> utterances) {

    public SessionTranscribeResponse {
        utterances = utterances == null ? List.of() : List.copyOf(utterances);
    }
}
