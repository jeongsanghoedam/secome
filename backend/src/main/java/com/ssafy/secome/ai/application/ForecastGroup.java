package com.ssafy.secome.ai.application;

/**
 * 한 시야(다음 구간 / 그다음 구간)에 묶인 제안들.
 *
 * <p>{@code body} 는 그 시야의 제안만 남긴 JSON 이다. 연혁의 미래 칸이 이걸 그대로 저장한다 —
 * 화면이 두 칸으로 나뉘어 있어 응답 전체를 양쪽에 복사해 두면 같은 제안이 두 번 보인다.
 *
 * <p>{@code headline} 은 가장 근거가 강한 제안의 문장이다. 제안 목록은 근거가 강한 순으로
 * 정렬돼 오므로 맨 앞을 쓴다.
 */
public record ForecastGroup(String headline, String body, int count) {
}
