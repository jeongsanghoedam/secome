package com.ssafy.secome.ai.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AiCallCounterTest {

    private static final Long 회원 = 1L;
    private static final Instant 정시 = Instant.parse("2026-08-03T11:00:00Z");

    @Test
    @DisplayName("한도 안에서는 전부 통과한다")
    void 한도_안() {
        AiCallCounter counter = counterAt(정시, new AiCallQuota(3, 10));

        assertThat(counter.tryConsume(회원).allowed()).isTrue();
        assertThat(counter.tryConsume(회원).allowed()).isTrue();
        assertThat(counter.tryConsume(회원).allowed()).isTrue();
    }

    @Test
    @DisplayName("분 한도를 넘으면 막는다")
    void 분_한도_초과() {
        AiCallCounter counter = counterAt(정시, new AiCallQuota(2, 10));
        consume(counter, 2);

        assertThat(counter.tryConsume(회원).blocked()).isTrue();
    }

    @Test
    @DisplayName("다음 분이 되면 다시 통과한다")
    void 분_윈도_전환() {
        MutableClock clock = new MutableClock(정시);
        AiCallCounter counter = new AiCallCounter(new AiCallQuota(2, 10), clock);
        consume(counter, 2);

        clock.moveTo(Instant.parse("2026-08-03T11:01:00Z"));

        assertThat(counter.tryConsume(회원).allowed()).isTrue();
    }

    @Test
    @DisplayName("분 윈도는 첫 요청이 아니라 벽시계 분 경계에서 끊긴다 — 경계에서 한도의 두 배가 통과한다")
    void 분_윈도_벽시계_기준() {
        MutableClock clock = new MutableClock(Instant.parse("2026-08-03T11:00:59Z"));
        AiCallCounter counter = new AiCallCounter(new AiCallQuota(2, 10), clock);
        consume(counter, 2);
        assertThat(counter.tryConsume(회원).blocked()).isTrue();

        // 1 초 뒤인데 윈도가 바뀐다. 이 결함을 시간 한도가 덮는다(AiCallQuota 주석).
        clock.moveTo(Instant.parse("2026-08-03T11:01:00Z"));

        assertThat(counter.tryConsume(회원).allowed()).isTrue();
        assertThat(counter.tryConsume(회원).allowed()).isTrue();
    }

    @Test
    @DisplayName("시간 한도를 넘으면 분 한도가 남아 있어도 막는다")
    void 시간_한도_초과() {
        MutableClock clock = new MutableClock(정시);
        AiCallCounter counter = new AiCallCounter(new AiCallQuota(2, 3), clock);
        consume(counter, 2);

        clock.moveTo(Instant.parse("2026-08-03T11:01:00Z"));
        assertThat(counter.tryConsume(회원).allowed()).isTrue();

        // 분 한도는 1 회 남았지만 시간 한도(3)를 다 썼다
        assertThat(counter.tryConsume(회원).blocked()).isTrue();
    }

    @Test
    @DisplayName("시간이 바뀌면 시간 한도도 다시 찬다")
    void 시간_윈도_전환() {
        MutableClock clock = new MutableClock(정시);
        AiCallCounter counter = new AiCallCounter(new AiCallQuota(2, 2), clock);
        consume(counter, 2);

        clock.moveTo(Instant.parse("2026-08-03T12:00:00Z"));

        assertThat(counter.tryConsume(회원).allowed()).isTrue();
    }

    @Test
    @DisplayName("분 한도에 막힌 요청은 시간 한도를 깎지 않는다")
    void 거부된_요청은_다른_한도를_깎지_않는다() {
        MutableClock clock = new MutableClock(정시);
        AiCallCounter counter = new AiCallCounter(new AiCallQuota(2, 3), clock);
        consume(counter, 2);
        assertThat(counter.tryConsume(회원).blocked()).isTrue();

        clock.moveTo(Instant.parse("2026-08-03T11:01:00Z"));

        // 거부된 요청이 시간 한도를 먹었다면 여기서 막힌다 (시간 한도 3 중 2 만 썼어야 한다)
        assertThat(counter.tryConsume(회원).allowed()).isTrue();
    }

    @Test
    @DisplayName("회원이 다르면 한도를 따로 센다")
    void 회원별_분리() {
        AiCallCounter counter = counterAt(정시, new AiCallQuota(2, 10));
        consume(counter, 2);
        assertThat(counter.tryConsume(회원).blocked()).isTrue();

        assertThat(counter.tryConsume(2L).allowed()).isTrue();
    }

    @Test
    @DisplayName("통과한 결정에는 기다릴 시간이 없다")
    void 통과에는_대기가_없다() {
        AiCallCounter counter = counterAt(정시, new AiCallQuota(2, 10));

        assertThat(counter.tryConsume(회원).retryAfter()).isZero();
    }

    @Test
    @DisplayName("분 한도에 막히면 다음 분까지 남은 시간을 알려준다")
    void 대기_시간_분() {
        AiCallCounter counter = counterAt(
                Instant.parse("2026-08-03T11:00:30Z"), new AiCallQuota(2, 10));
        consume(counter, 2);

        assertThat(counter.tryConsume(회원).retryAfter()).isEqualTo(Duration.ofSeconds(30));
    }

    @Test
    @DisplayName("시간 한도에 막히면 다음 시까지 남은 시간을 알려준다")
    void 대기_시간_시간() {
        MutableClock clock = new MutableClock(정시);
        AiCallCounter counter = new AiCallCounter(new AiCallQuota(2, 3), clock);
        consume(counter, 2);

        clock.moveTo(Instant.parse("2026-08-03T11:01:00Z"));
        assertThat(counter.tryConsume(회원).allowed()).isTrue();

        // 분 한도는 남았고 시간 한도만 찼다 → 12:00 까지 59 분
        assertThat(counter.tryConsume(회원).retryAfter()).isEqualTo(Duration.ofMinutes(59));
    }

    @Test
    @DisplayName("둘 다 찼으면 늦게 열리는 쪽을 알려준다 — 짧은 쪽을 주면 다시 와서 또 막힌다")
    void 대기_시간_둘_다_찬_경우() {
        AiCallCounter counter = counterAt(
                Instant.parse("2026-08-03T11:00:30Z"), new AiCallQuota(2, 2));
        consume(counter, 2);

        // 분은 30 초 뒤, 시간은 59 분 30 초 뒤에 열린다
        assertThat(counter.tryConsume(회원).retryAfter())
                .isEqualTo(Duration.ofMinutes(59).plusSeconds(30));
    }

    @Test
    @DisplayName("같은 순간에 몰려 들어와도 한도를 정확히 지킨다")
    void 동시_요청() throws InterruptedException {
        int 한도 = 5;
        int 요청수 = 50;
        AiCallCounter counter = counterAt(정시, new AiCallQuota(한도, 1000));
        AtomicInteger 통과 = new AtomicInteger();
        CountDownLatch 출발 = new CountDownLatch(1);
        CountDownLatch 도착 = new CountDownLatch(요청수);

        try (ExecutorService pool = Executors.newFixedThreadPool(요청수)) {
            for (int i = 0; i < 요청수; i++) {
                pool.submit(() -> {
                    try {
                        출발.await();
                        if (counter.tryConsume(회원).allowed()) {
                            통과.incrementAndGet();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        도착.countDown();
                    }
                });
            }
            출발.countDown();
            assertThat(도착.await(5, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(통과.get()).isEqualTo(한도);
    }

    private AiCallCounter counterAt(Instant now, AiCallQuota quota) {
        return new AiCallCounter(quota, Clock.fixed(now, ZoneOffset.UTC));
    }

    private void consume(AiCallCounter counter, int times) {
        for (int i = 0; i < times; i++) {
            assertThat(counter.tryConsume(회원).allowed()).isTrue();
        }
    }

    // Clock.fixed 는 못 움직여서 윈도 전환을 시험할 수 없다.
    private static final class MutableClock extends Clock {

        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        private void moveTo(Instant instant) {
            this.now = instant;
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
