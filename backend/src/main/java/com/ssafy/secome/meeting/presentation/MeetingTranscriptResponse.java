package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.MeetingTranscriptResult;
import com.ssafy.secome.meeting.domain.MeetingTranscriptStatus;
import java.util.List;

/**
 * 대화 로그 한 페이지.
 *
 * <p>{@code status} 로 분기해야 한다. 발언이 없는 회의와 아직 변환되지 않은 회의는 둘 다 빈
 * 배열로 오므로, 목록만 보면 구분할 수 없다.
 */
public record MeetingTranscriptResponse(
        MeetingTranscriptStatus status,
        List<UtteranceResponse> utterances,
        Long nextCursor,
        boolean hasNext
) {

    public static MeetingTranscriptResponse from(MeetingTranscriptResult result) {
        return new MeetingTranscriptResponse(
                result.status(),
                result.utterances().stream()
                        .map(UtteranceResponse::from)
                        .toList(),
                result.nextCursor(),
                result.hasNext());
    }
}
