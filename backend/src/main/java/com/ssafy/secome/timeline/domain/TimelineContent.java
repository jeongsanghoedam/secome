package com.ssafy.secome.timeline.domain;

/**
 * 항목을 다시 만들 때 통째로 갈아끼워지는 내용. 셋 다 문자열이라 인자로 늘어놓으면 순서를 바꿔
 * 넣어도 컴파일이 통과한다 — {@link TimelineCounts} 와 같은 이유로 묶었다.
 *
 * <p>{@code links} 는 근거 링크 JSON 이고 {@code body} 의 <b>형제</b>다. {@code body} 는 AI 응답
 * 원본이라 우리가 아는 ID 를 그 안에 주입할 수 없다 — 다음 구간 생성에 통째로 되돌아가는 왕복이
 * 무손실이어야 한다 (ADR 0020).
 */
public record TimelineContent(String headline, String body, String links) {

    /**
     * 제안 칸(FORECAST)의 내용. <b>링크가 없다</b> — 아직 일어나지 않은 일이라 근거로 걸 회의록도
     * 바뀐 문서도 없다.
     */
    public static TimelineContent forecast(String headline, String body) {
        return new TimelineContent(headline, body, null);
    }
}
