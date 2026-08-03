package com.ssafy.secome.ai.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.throwable;

import com.ssafy.secome.ai.domain.AiCallCounter;
import com.ssafy.secome.ai.domain.AiCallQuota;
import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AiCallLimiterTest {

    private static final Long 회원 = 1L;

    // 카운터를 목으로 바꾸지 않는다. 목으로 두면 "한도가 남았으면 통과, 없으면 던진다" 라는
    // 이 클래스의 유일한 규칙이 목 설정을 다시 읽는 일이 되어 아무것도 확인하지 못한다.
    private final AiCallLimiter limiter = new AiCallLimiter(new AiCallCounter(
            new AiCallQuota(2, 10), Clock.fixed(Instant.parse("2026-08-03T11:00:00Z"), ZoneOffset.UTC)));

    @Test
    @DisplayName("한도가 남았으면 통과한다")
    void 한도_안() {
        assertThatCode(() -> limiter.requireWithinLimit(회원)).doesNotThrowAnyException();
        assertThatCode(() -> limiter.requireWithinLimit(회원)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("한도를 넘으면 429 AI_004 로 던진다")
    void 한도_초과() {
        limiter.requireWithinLimit(회원);
        limiter.requireWithinLimit(회원);

        assertThatThrownBy(() -> limiter.requireWithinLimit(회원))
                .isInstanceOf(AiCallRateExceededException.class)
                .extracting(e -> ((AiCallRateExceededException) e).getErrorCode())
                .isEqualTo(ErrorCode.AI_004);
    }

    @Test
    @DisplayName("예외 메시지에 회원 번호가 담긴다 — 4xx 로그에서 누가 걸렸는지 보려면 필요하다")
    void 예외에_회원이_담긴다() {
        limiter.requireWithinLimit(회원);
        limiter.requireWithinLimit(회원);

        assertThatThrownBy(() -> limiter.requireWithinLimit(회원))
                .hasMessageContaining("회원 1");
    }

    @Test
    @DisplayName("예외가 언제 풀리는지를 들고 나간다 — 11:00:00 에 막혔으니 다음 분까지 60 초")
    void 예외에_대기_시간이_담긴다() {
        limiter.requireWithinLimit(회원);
        limiter.requireWithinLimit(회원);

        assertThatThrownBy(() -> limiter.requireWithinLimit(회원))
                .asInstanceOf(throwable(AiCallRateExceededException.class))
                .extracting(BusinessException::retryAfter)
                .isEqualTo(Optional.of(Duration.ofSeconds(60)));
    }
}
