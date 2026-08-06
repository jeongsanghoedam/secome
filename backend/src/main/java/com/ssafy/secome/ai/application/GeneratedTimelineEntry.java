package com.ssafy.secome.ai.application;

/**
 * AI 가 만든 연혁 항목 하나.
 *
 * <p>{@code body} 는 <b>응답 JSON 원본</b>이다. 파싱해서 다시 조립하지 않는 이유는, 이것을
 * 다음 구간 생성에 통째로 되돌려 보내야 해서다 — 중간에 한 필드라도 흘리면 미결 전환과 제안
 * 채점이 조용히 나빠진다 (ADR 0020).
 *
 * <p>숫자들은 그 원본에서 세어 둔 값이다. 접힌 카드와 푸시 알림이 본문을 파싱하지 않게 한다.
 * 회의 수와 문서 변경 수는 여기 없다 — AI 가 아니라 부르는 쪽이 이미 아는 값이다.
 *
 * <p>{@code next}/{@code afterNext} 는 제안이 없으면 null 이다. 빈 미래 칸은 정상이다.
 */
public record GeneratedTimelineEntry(
        String body,
        String headline,
        int decisionCount,
        int openIssueCount,
        int resolvedCount,
        ForecastGroup next,
        ForecastGroup afterNext) {
}
