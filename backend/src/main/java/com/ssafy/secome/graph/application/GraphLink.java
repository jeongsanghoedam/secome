package com.ssafy.secome.graph.application;

/** 그래프의 선 하나. weight 는 프론트 물리 시뮬레이션의 상대 강도로 쓰인다. */
public record GraphLink(
        String source,
        String target,
        GraphEdgeType type,
        double weight
) {
}
