package com.ssafy.secome.ai.domain;

/**
 * 한 사람이 AI 를 얼마나 자주 부를 수 있는지.
 *
 * <p><b>분 한도만으로는 부족하다.</b> 고정 윈도는 경계에서 한도의 두 배가 통과한다 — 11:59:59 에
 * 10 회, 12:00:00 에 10 회면 1 초에 20 회다. 시간 한도가 그 구멍을 덮는다. 두 한도는 넉넉하게
 * 두 겹 두른 게 아니라, 고정 윈도를 고른 대가를 갚는 짝이다.
 *
 * <p>실제 수치는 {@code application.yml} 의 {@code ai.rate-limit} 에 있다. 여기에 기본값을 두면
 * 같은 수가 두 곳에 생겨, 한쪽만 고쳤을 때 어느 쪽이 참인지 알 수 없다.
 */
public record AiCallQuota(int perMinute, int perHour) {

    public AiCallQuota {
        if (perMinute <= 0 || perHour <= 0) {
            throw new IllegalArgumentException(
                    "한도는 1 이상이어야 한다: perMinute=%d, perHour=%d".formatted(perMinute, perHour));
        }
        // 시간 한도가 분 한도보다 작으면 분 한도에 닿을 수 없다. 설정 실수다.
        if (perHour < perMinute) {
            throw new IllegalArgumentException(
                    "시간 한도가 분 한도보다 작다: perMinute=%d, perHour=%d".formatted(perMinute, perHour));
        }
    }
}
