package com.ssafy.secome.ai.infrastructure;

import java.util.List;

// POST /ai/meetings/finalize 응답. result는 "## 최종 회의록"과 "## 문서 갱신 제안"
// 두 섹션이 합쳐진 markdown 문자열이라, 호출하는 쪽이 헤딩 기준으로 쪼개야 한다
// (LLM 출력이라 형식이 100% 보장되지 않음 — ai/docs/API.md 4.7 "result 파싱" 참고).
public record FinalizeMeetingResponse(
        String meetingTitle,
        String result,
        List<ReferencedDocument> referencedDocuments) {
}
