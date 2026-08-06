package com.ssafy.secome.graph.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReferenceParserTest {

    @Test
    @DisplayName("[[제목]] 을 정규화된 제목으로 뽑는다")
    void 위키링크_추출() {
        assertThat(ReferenceParser.wikiTitles("이건 [[API 명세]] 와 [[  회의   정리 ]] 참고"))
                .containsExactlyInAnyOrder("api 명세", "회의 정리");
    }

    @Test
    @DisplayName("여닫는 괄호가 안 맞으면 무시한다")
    void 깨진_위키링크() {
        assertThat(ReferenceParser.wikiTitles("[[열림만 있고")).isEmpty();
        assertThat(ReferenceParser.wikiTitles("[[]]")).isEmpty();
    }

    @Test
    @DisplayName("에디터가 이스케이프해 저장한 [[제목]] 도 인식한다")
    void 이스케이프된_위키링크() {
        // prosemirror-markdown 직렬화기가 텍스트 속 [ ] 를 무조건 \[ \] 로 이스케이프해 저장한다
        assertThat(ReferenceParser.wikiTitles("이건 \\[\\[API 명세\\]\\] 참고"))
                .containsExactly("api 명세");
    }

    @Test
    @DisplayName("내부 문서 링크의 UUID 를 뽑는다")
    void 내부_링크_추출() {
        UUID id = UUID.fromString("3fa85f64-5717-4562-b3fc-2c963f66afa6");
        String markdown = "[문서](/projects/1/documents/" + id + ") 참고"
                + " 그리고 [외부](https://example.com/외부)";
        assertThat(ReferenceParser.linkedDocumentIds(markdown)).containsExactly(id);
    }

    @Test
    @DisplayName("제목 정규화는 공백을 축약하고 소문자로 만든다")
    void 제목_정규화() {
        assertThat(ReferenceParser.normalizeTitle("  API   Spec  ")).isEqualTo("api spec");
        assertThat(ReferenceParser.normalizeTitle(null)).isEmpty();
    }
}
