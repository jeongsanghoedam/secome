package com.ssafy.secome.ai.application;

import java.util.List;

/**
 * 더 물어볼 질문과, 얼마나 더 담을 수 있는지.
 *
 * <p>개수 둘을 함께 주는 이유는 <b>중간에 나갔다 돌아온 프론트가 여유를 알 방법이 없어서</b>다.
 * 이게 없으면 상한이 찼는지를 답변 추가가 409 를 줄 때 비로소 알게 된다. 서버는 페이로드를
 * 만들려고 문답을 어차피 전부 읽으므로 비용이 0 이다.
 *
 * @param questions  더 물으면 좋을 질문. <b>비어 있어도 정상</b>이다 — "더 물을 것 없음"이라는 뜻
 * @param totalCount 지금까지 쌓인 문답 수. <b>조회 시점 스냅샷</b>이라 그 사이 다른 추가가 끼면
 *                   어긋날 수 있다 — 최종 방어는 답변 추가 쪽의 상한 검사다
 * @param maxCount   프로젝트당 담을 수 있는 최대 문답 수. 프론트가 이 값을 하드코딩하지 않도록
 *                   서버 상수를 그대로 노출한다 — 상한을 조정해도 프론트 배포가 걸리지 않는다
 */
public record InterviewQuestionRecommendation(List<String> questions, int totalCount, int maxCount) {
}
