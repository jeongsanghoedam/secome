package com.ssafy.secome.ai.application;

import java.util.List;

/**
 * 한 구간을 요약해 달라고 AI 에 보내는 재료.
 *
 * <p>무엇이 한 구간인지는 부르는 쪽이 정한다 — 여기서는 사람이 읽는 표기와 그 안에서 일어난
 * 일만 싣는다.
 *
 * <p>{@code previousEntryBody} 는 직전 구간 항목의 JSON 원본이다. 미결이 해소됐는지와 지난
 * 제안이 처리됐는지가 전부 여기서 나오므로, <b>저장된 것을 손대지 않고 그대로</b> 넘겨야 한다
 * (ADR 0020). 첫 구간이면 null 이고, 그때 해결·채점은 빈 목록으로 온다.
 */
public record TimelinePeriodInput(
        String periodLabel,
        List<TimelineMeetingNote> meetingNotes,
        List<String> appliedDocuments,
        List<String> createdDocuments,
        String previousEntryBody) {
}
