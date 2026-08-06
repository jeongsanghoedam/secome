package com.ssafy.secome.ai.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * timeline 도메인이 연혁 항목 생성을 요청하는 경계 (MeetingSummaryService 와 같은 패턴).
 *
 * <p>메서드가 둘인 이유는 <b>한도를 세는 경로와 세지 않는 경로가 다르기 때문</b>이다.
 * 주간 배치는 사용자가 부른 것이 아니라 STT 와 같은 이유로 한도 밖이고, 사람이 눌러서 다시
 * 만드는 것은 한도 안이다 (backend/docs/spec/ai-call-rate-limit.md).
 */
@Service
@RequiredArgsConstructor
public class TimelineEntryAiService {

    private final TimelineEntryComposer timelineEntryComposer;
    private final AiCallLimiter aiCallLimiter;

    /** 주간 배치가 부른다. 사용자 요청이 아니라 한도를 세지 않는다. */
    public GeneratedTimelineEntry compose(TimelinePeriodInput input) {
        return timelineEntryComposer.compose(input);
    }

    /** 사람이 다시 만들라고 눌렀을 때. 이 경로만 한도를 센다. */
    public GeneratedTimelineEntry composeRequestedBy(TimelinePeriodInput input, Long requesterId) {
        aiCallLimiter.requireWithinLimit(requesterId);
        return timelineEntryComposer.compose(input);
    }
}
