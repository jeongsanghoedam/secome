package com.ssafy.secome.graph.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HtmlTextExtractorTest {

    @Test
    @DisplayName("태그를 제거하고 평문만 남긴다")
    void 태그_제거() {
        String html = "<p>회의 <strong>안건</strong> 정리</p><ul><li>API 설계</li><li>일정</li></ul>";
        assertThat(HtmlTextExtractor.toPlainText(html)).isEqualTo("회의 안건 정리 API 설계 일정");
    }

    @Test
    @DisplayName("HTML 엔티티를 원래 문자로 복원한다")
    void 엔티티_복원() {
        assertThat(HtmlTextExtractor.toPlainText("<p>A&nbsp;&amp;&nbsp;B &lt;주의&gt;</p>"))
                .isEqualTo("A & B <주의>");
    }

    @Test
    @DisplayName("null 이나 빈 문자열은 빈 문자열이 된다")
    void 빈_입력() {
        assertThat(HtmlTextExtractor.toPlainText(null)).isEmpty();
        assertThat(HtmlTextExtractor.toPlainText("  ")).isEmpty();
    }

    @Test
    @DisplayName("인라인 태그 경계에서는 단어가 붙지 않는다")
    void 공백_정리() {
        assertThat(HtmlTextExtractor.toPlainText("<h2>제목</h2><p>본문</p>")).isEqualTo("제목 본문");
    }
}
