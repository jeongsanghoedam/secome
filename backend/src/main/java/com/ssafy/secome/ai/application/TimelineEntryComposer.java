package com.ssafy.secome.ai.application;

/**
 * 한 구간의 재료로 연혁 항목을 짓는 바깥 세계. 구현은 {@code infrastructure} 에 있다 —
 * 이 인터페이스가 있어야 {@code application} 이 HTTP 클라이언트를 모른 채로 있을 수 있다
 * (ADR 0013).
 */
public interface TimelineEntryComposer {

    GeneratedTimelineEntry compose(TimelinePeriodInput input);
}
