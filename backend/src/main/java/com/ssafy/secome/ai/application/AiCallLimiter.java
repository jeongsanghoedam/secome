package com.ssafy.secome.ai.application;

import com.ssafy.secome.ai.domain.AiCallCounter;
import com.ssafy.secome.ai.domain.AiCallDecision;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * AI 를 부르기 전에 이 사람이 그래도 되는지 본다.
 *
 * <p><b>여기가 경계다.</b> {@code presentation} 의 인터셉터가 아니라 {@code ai/application} 에
 * 두는 이유는 두 가지다. 첫째, 한도를 볼 수 있는 가장 안쪽이면서 {@code memberId} 가 아직 남아
 * 있는 유일한 자리다 — {@code AiServerClient} 는 요청 DTO 만 알고 요청자를 모른다. 둘째, 여기서
 * 막으면 멤버십·중복 검사에서 이미 걸러질 요청에 한도를 쓰지 않는다.
 *
 * <p>사용자가 부르지 않는 경로({@link SessionTranscribeService} — 스케줄러가 돌린다)는 여기를
 * 지나지 않는다. 요청자가 없으니 셀 대상도 없다.
 *
 * <p>로그는 남기지 않는다. {@code GlobalExceptionHandler} 가 4xx 한 줄에 예외 맥락을 붙이므로
 * {@code memberId} 는 거기서 나온다. 여기서 또 남기면 같은 사건이 두 줄이 된다.
 */
@Service
@RequiredArgsConstructor
public class AiCallLimiter {

    private final AiCallCounter aiCallCounter;

    /** 한도가 남았으면 한 번을 깎고 돌아온다. 남지 않았으면 언제 풀리는지를 실어 던진다. */
    public void requireWithinLimit(Long memberId) {
        AiCallDecision decision = aiCallCounter.tryConsume(memberId);
        if (decision.blocked()) {
            throw new AiCallRateExceededException(memberId, decision.retryAfter());
        }
    }
}
