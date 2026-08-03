package com.ssafy.secome.document.application;

import java.util.List;
import java.util.UUID;

// 갱신할 문서 ID 목록 (1번 추천 API 결과 중 사용자가 고른 것)
public record DocumentRevisionJobCreateCommand(List<UUID> documentIds) {
}
