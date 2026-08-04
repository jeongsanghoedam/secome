package com.ssafy.secome.document.presentation;

import com.ssafy.secome.ai.application.DraftSpec;
import com.ssafy.secome.document.domain.Document;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

// 서류 한 건의 초안 요청. 여기 담기는 값은 전부 AI 프롬프트에 통째로 실리므로 상한을 둔다.
public record AiDraftRequest(

        @Schema(description = "만들 서류 이름. 추천 응답의 title 이거나 사용자가 직접 적은 값",
                example = "요구사항 명세서")
        @NotBlank(message = "제목은 필수 입력값입니다.")
        @Size(max = Document.TITLE_MAX_LENGTH, message = "제목은 300자를 넘을 수 없습니다.")
        String title,

        @Schema(description = "이 서류에 무엇을 담을지. 추천 응답의 description 을 그대로 넣으면 된다",
                example = "STT·요약 요구정의.")
        @Size(max = DESCRIPTION_MAX_LENGTH, message = "설명은 300자를 넘을 수 없습니다.")
        String description,

        @Schema(description = "이번에 함께 만드는 전체 서류 제목. 내용이 겹치지 않게 하는 데 쓴다. "
                + "자기 자신이 들어 있어도 무방하다")
        @Size(max = SIBLING_TITLES_MAX_SIZE, message = "함께 만드는 서류는 30건을 넘을 수 없습니다.")
        List<
                @NotBlank(message = "함께 만드는 서류 제목은 비어 있을 수 없습니다.")
                @Size(max = Document.TITLE_MAX_LENGTH, message = "제목은 300자를 넘을 수 없습니다.")
                String> siblingTitles
) {

    /**
     * 추천 응답의 {@code description} 상한과 같은 수여야 한다. 추천으로 받은 값을 그대로 여기
     * 실었는데 우리 API 가 400 으로 거절하면 자기모순이라, {@link TemplateRecommendationsResponse}
     * 가 이 값으로 잘라서 내보낸다.
     */
    public static final int DESCRIPTION_MAX_LENGTH = 300;

    // 정상 요청은 서류 몇 건이라 걸리지 않는다. 프롬프트에 통째로 들어가는 목록이라 상한만 둔다.
    public static final int SIBLING_TITLES_MAX_SIZE = 30;

    // siblingTitles 는 한 건만 만들 때 생략된다. null 정규화는 DraftSpec 이 맡는다.
    public DraftSpec toSpec() {
        return new DraftSpec(title, description, siblingTitles);
    }
}
