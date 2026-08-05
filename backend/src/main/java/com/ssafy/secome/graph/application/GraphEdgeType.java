package com.ssafy.secome.graph.application;

/** 엣지가 무엇을 근거로 생겼는지. 프론트는 이 값으로 색·파티클·물리 계수를 다르게 준다. */
public enum GraphEdgeType {
    HIERARCHY, REFERENCE, MEETING_REF, KEYWORD
}
