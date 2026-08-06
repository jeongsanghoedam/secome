package com.ssafy.secome.timeline.application;

import java.util.List;
import java.util.UUID;

/**
 * 연혁 카드가 "이 요약의 근거" 로 거는 링크. 이 record 의 모양이 그대로 JSON 이 되고,
 * 화면이 그 계약에 맞춰 링크를 건다.
 *
 * <pre>
 * {"meetings":  [{"id": 15, "title": "3차 회의 (운영 정책 변경 및 관련 문서 갱신)"}],
 *  "documents": [{"id": "3f2a1c9e-...", "title": "쇼핑몰 요구사항 명세서"}]}
 * </pre>
 *
 * <p><b>ID 를 AI 에 물어보지 않는다.</b> 물어보면 지어낼 수 있고, 백엔드는 이미 정확한 값을
 * 들고 있다. 그래서 이 목록은 요약의 재료를 모을 때 함께 만들어진다.
 *
 * <p><b>{@code body} 안이 아니라 형제로 둔다.</b> {@code body} 는 다음 구간 생성에 통째로
 * 되돌아가는 AI 응답 원본이라, 우리가 아는 값을 섞어 넣으면 그 왕복이 무손실이 아니게 된다
 * (ADR 0020).
 */
public record TimelineLinks(List<MeetingLink> meetings, List<DocumentLink> documents) {

    /** 그 구간에서 <b>회의록이 있는</b> 회의 하나. 회의가 열린 순서로 늘어선다. */
    public record MeetingLink(Long id, String title) {
    }

    /**
     * 그 구간에 <b>적용된 갱신</b>의 문서 하나. {@code id} 는 UUID 문자열로 나간다.
     *
     * <p><b>{@code title} 은 {@code body.changedDocs[].title} 과 글자까지 같다.</b> 둘 다 적용된
     * 갱신의 제목 스냅샷 하나에서 나오고, AI 서버는 요청에 준 표기를 그대로 되돌려 준다.
     * 화면이 이 일치를 전제로 문서 변경 줄에 링크를 건다 — 깨지면 링크가 조용히 사라진다.
     */
    public record DocumentLink(UUID id, String title) {
    }
}
