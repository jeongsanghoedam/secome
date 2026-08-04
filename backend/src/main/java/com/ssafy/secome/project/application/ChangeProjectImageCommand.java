package com.ssafy.secome.project.application;

/** 대표 이미지 교체 요청. HTTP 를 모르는 형태로 바꿔서 넘긴다. */
public record ChangeProjectImageCommand(Long projectId, Long requesterId, byte[] bytes) {
}
