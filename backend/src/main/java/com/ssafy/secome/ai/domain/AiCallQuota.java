package com.ssafy.secome.ai.domain;

/**
 * 한 사람이 AI 를 얼마나 자주 부를 수 있는지.
 *
 * <p><b>분 한도만으로는 부족하다.</b> 고정 윈도는 경계에서 한도의 두 배가 통과한다 — 11:59:59 에
 * 10 회, 12:00:00 에 10 회면 1 초에 20 회다. 시간 한도가 그 구멍을 덮는다. 두 한도는 넉넉하게
 * 두 겹 두른 게 아니라, 고정 윈도를 고른 대가를 갚는 짝이다.
 */
public record AiCallQuota(int perMinute, int perHour) {

    // 회의 종료 직후가 세 기능(회의록 → 문서 갱신 추천 → 어시스턴트 질문)을 연달아 쓰는
    // 시점이라, 분 한도가 낮으면 악용자가 아니라 성실한 사용자가 걸린다. 막으려는 건 무한
    // 재시도와 스크립트 남용이고 그건 분당 수십 회부터라, 10 회로 둬도 방어력은 그대로다.
    public static final AiCallQuota DEFAULT = new AiCallQuota(10, 30);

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
