package com.ssafy.secome.ai.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;

/**
 * POST /ai/projects/timeline-entry 요청 (ai/docs/API.md 4.8).
 *
 * <p>{@code previousEntry} 를 {@code JsonNode} 로 두는 것이 핵심이다. 직전 구간 항목은 우리가
 * 저장해 둔 AI 응답 원본이고, 그걸 <b>손대지 않고 그대로</b> 되돌려 보내야 한다. 타입을 박아 두면
 * 나중에 응답 스키마가 넓어졌을 때 저장된 옛 항목의 필드가 조용히 떨어져 나간다 (ADR 0020).
 * 첫 구간이면 null 이다.
 */
public record TimelineEntryRequest(
        String periodLabel,
        List<MeetingNote> meetingNotes,
        List<String> appliedDocuments,
        List<String> createdDocuments,
        JsonNode previousEntry) {

    public record MeetingNote(String title, String content) {
    }
}
