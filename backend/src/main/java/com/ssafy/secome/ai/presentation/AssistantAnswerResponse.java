package com.ssafy.secome.ai.presentation;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "어시스턴트 답변")
public record AssistantAnswerResponse(
        @Schema(
                description = "마크다운 답변. 출처는 별도 목록이 아니라 본문 안에 "
                        + "`[문서 제목](projects/{projectId}/documents/{documentId})` 링크로 들어 있다.",
                example = "구글 로그인만 지원합니다 [API 명세서](projects/7/documents/2222)."
        )
        String answer
) {
}
