package com.ssafy.secome.ai.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;
import java.time.Duration;
import java.util.Optional;

/**
 * 짧은 시간에 AI 를 너무 자주 불렀다. <b>다시 물어도 지금은 같다</b> — 윈도가 넘어가야 풀린다.
 *
 * <p>{@link AssistantUnavailableException}(503) 과 갈라놓아야 한다. 저쪽은 "우리가 실패했으니
 * 다시 시도해도 된다" 이고 이쪽은 "당신이 너무 많이 불렀으니 기다려야 한다" 다. 프론트가 자동
 * 재시도를 붙일 수 있는 쪽은 저쪽뿐이다 — 이 응답에 재시도를 걸면 한도만 더 깎는다.
 *
 * <p>언제 풀리는지를 들고 다니므로 {@code GlobalExceptionHandler} 가 {@code Retry-After} 로
 * 옮긴다. 기다릴 시간을 메시지에도 넣는다 — 4xx 로그에서 한도가 얼마나 빡빡한지 보인다.
 */
public class AiCallRateExceededException extends BusinessException {

    private final Duration retryAfter;

    public AiCallRateExceededException(Long memberId, Duration retryAfter) {
        super(ErrorCode.AI_004, "회원 " + memberId + " 가 AI 호출 한도를 넘었습니다. "
                + retryAfter.toSeconds() + "초 뒤에 풀립니다.");
        this.retryAfter = retryAfter;
    }

    @Override
    public Optional<Duration> retryAfter() {
        return Optional.of(retryAfter);
    }
}
