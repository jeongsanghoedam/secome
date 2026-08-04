package com.ssafy.secome.document.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.domain.DocumentCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;

// 저장이 끝난 초안. DocumentCreateResponse 를 재사용하지 않는 것은 거기에 title·category 가 없어서다.
// 요청 제목과 응답 제목이 다를 수 있어(AI 가 표준 표기로 고친다) 화면이 무엇을 보여줄지 알아야 한다.
public record AiDraftResponse(
        UUID id,
        Long projectId,

        // enum 전체가 아니라 초안에 실제로 배정되는 값만 적는다. MEETING_NOTE 는 회의 후 문서
        // 갱신 판정이 쓰는 카테고리라 초안에 금지고(DraftCategoryMapper), RETROSPECTIVE 는
        // 배정하는 제목이 없다.
        @Schema(description = "제목으로 정해진 카테고리. 아는 서류가 아니면 OTHER",
                allowableValues = {"PLANNING", "SPECIFICATION", "OTHER"})
        DocumentCategory category,

        @Schema(description = "AI 가 표준 표기로 고친 제목. 요청 값과 다를 수 있으니 화면은 이 값을 쓸 것",
                example = "요구사항 명세서")
        String title,

        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
        LocalDateTime createdAt
) {

    public static AiDraftResponse from(DocumentResult document) {
        return new AiDraftResponse(
                document.id(),
                document.projectId(),
                document.category(),
                document.title(),
                document.createdAt()
        );
    }
}
