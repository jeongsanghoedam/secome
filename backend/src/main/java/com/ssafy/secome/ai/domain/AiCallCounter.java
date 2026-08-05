package com.ssafy.secome.ai.domain;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 회원별 AI 호출 횟수를 고정 윈도로 센다.
 *
 * <p><b>이것은 횟수 제한이지 동시 실행 제한이 아니다.</b> 분당 10 회 한도는 한 사람이 10 개를
 * <i>동시에</i> 던지는 것을 허용한다. AI 호출은 최대 200 초 걸리므로(AiRestClientConfig) 그
 * 10 개는 200 초 동안 톰캣 스레드와 DB 커넥션을 붙잡는다. 누적 토큰 낭비는 이걸로 막지만
 * 스레드·커넥션 고갈은 못 막는다 — 그건 세마포어가 할 일이고, 알고 미뤘다.
 *
 * <p>메모리에만 둔다. 운영 인스턴스가 하나뿐이라 지금은 이걸로 맞다. 늘리면 인스턴스마다 따로
 * 세어 실제 한도가 인스턴스 수만큼 커지므로, 그때 Redis 로 옮겨야 한다.
 *
 * <p>재시작하면 카운트가 사라진다. 배포 직후 한 번 한도가 초기화된다는 뜻인데, 그 틈으로 얻는
 * 것이 요청 몇 번이라 감당한다.
 *
 * <p><b>만료된 카운터를 지우지 않는다.</b> 항목은 요청 수가 아니라 <b>AI 를 한 번이라도 부른
 * 회원 수</b>만큼 늘어난다. 오래된 항목은 다음 호출 때 그 자리에서 리셋되므로 쌓이지 않는다.
 * 회원 수가 메모리를 위협할 규모가 되면 그때 정리를 넣는다.
 */
public class AiCallCounter {

    private final AiCallQuota quota;
    private final Clock clock;
    private final Map<Long, MemberWindows> windowsByMember = new ConcurrentHashMap<>();

    public AiCallCounter(AiCallQuota quota, Clock clock) {
        this.quota = quota;
        this.clock = clock;
    }

    /**
     * 한도가 남았으면 한 번을 깎고 허용하고, 남지 않았으면 아무것도 바꾸지 않고 언제 풀리는지를
     * 함께 알려준다.
     *
     * <p>확인과 깎기를 두 메서드로 나누면 그 사이로 동시 요청이 끼어들어 둘 다 통과한다. 이름에
     * "그리고" 가 들어가지만 쪼갤 수 없다 — 한 덩어리여야 하는 것이 이 메서드의 존재 이유다.
     */
    public AiCallDecision tryConsume(Long memberId) {
        return windowsByMember
                .computeIfAbsent(memberId, id -> new MemberWindows(quota))
                .tryConsume(clock.instant());
    }

    /**
     * 한 회원의 분·시간 윈도.
     *
     * <p><b>둘 다 검사한 뒤에 둘 다 올린다.</b> 분 한도를 먼저 올려버리면, 시간 한도에 막혀
     * 거부된 요청이 분 한도까지 깎아먹는다. 사용자는 부르지도 못한 호출의 값을 치른다.
     */
    private static final class MemberWindows {

        private final FixedWindow minute;
        private final FixedWindow hour;

        private MemberWindows(AiCallQuota quota) {
            this.minute = new FixedWindow(ChronoUnit.MINUTES, quota.perMinute());
            this.hour = new FixedWindow(ChronoUnit.HOURS, quota.perHour());
        }

        // 회원마다 자물쇠가 따로라 서로를 기다리지 않는다. 한 회원의 두 윈도만 함께 잠근다.
        private synchronized AiCallDecision tryConsume(Instant now) {
            minute.rollOverIfElapsed(now);
            hour.rollOverIfElapsed(now);

            if (minute.isFull() || hour.isFull()) {
                return AiCallDecision.blockFor(retryAfter(now));
            }
            minute.increase();
            hour.increase();
            return AiCallDecision.allow();
        }

        /**
         * 찬 윈도 중 <b>가장 늦게 열리는</b> 쪽까지. 짧은 쪽을 알려주면 사용자가 그때 다시 와서
         * 429 를 한 번 더 받는다 — 분이 넘어가도 시간 한도가 차 있으면 여전히 막힌다.
         */
        private Duration retryAfter(Instant now) {
            Duration wait = Duration.ZERO;
            if (minute.isFull()) {
                wait = later(wait, minute.timeUntilNextWindow(now));
            }
            if (hour.isFull()) {
                wait = later(wait, hour.timeUntilNextWindow(now));
            }
            return wait;
        }

        private static Duration later(Duration a, Duration b) {
            return a.compareTo(b) >= 0 ? a : b;
        }
    }

    /**
     * 벽시계에 맞춘 고정 윈도. 첫 요청 시각이 아니라 분·시 경계에서 끊긴다 — 사용자마다 다른
     * 시점에 리셋되면 "언제 다시 되는지" 를 안내할 수 없다.
     */
    private static final class FixedWindow {

        private final ChronoUnit unit;
        private final int limit;

        private Instant start;
        private int count;

        private FixedWindow(ChronoUnit unit, int limit) {
            this.unit = unit;
            this.limit = limit;
        }

        private void rollOverIfElapsed(Instant now) {
            Instant current = now.truncatedTo(unit);
            if (!current.equals(start)) {
                start = current;
                count = 0;
            }
        }

        private boolean isFull() {
            return count >= limit;
        }

        // rollOverIfElapsed 를 지난 뒤라 start 는 now 를 담은 윈도의 시작이다. 그래서 이 값은
        // 항상 0 보다 크다.
        private Duration timeUntilNextWindow(Instant now) {
            return Duration.between(now, start.plus(1, unit));
        }

        private void increase() {
            count++;
        }
    }
}
