package com.ssafy.secome.document.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FlexmarkDocumentContentRendererTest {

    private final FlexmarkDocumentContentRenderer renderer = new FlexmarkDocumentContentRenderer();

    @Test
    @DisplayName("첫 H1 은 지운다 - 제목은 문서 title 로 따로 저장돼 화면에 이미 나온다")
    void 첫_H1_제거() {
        String html = renderer.toHtml("""
                # 요구사항 명세서

                본문 첫 문단.
                """);

        assertThat(html).doesNotContain("요구사항 명세서");
        assertThat(html).contains("<p>본문 첫 문단.</p>");
    }

    @Test
    @DisplayName("본문 중간의 H1 은 사용자가 쓴 소제목일 수 있어 남긴다")
    void 중간_H1_유지() {
        String html = renderer.toHtml("""
                # 지워질 제목

                문단.

                # 남을 제목
                """);

        assertThat(html).doesNotContain("지워질 제목");
        assertThat(html).contains("<h1>남을 제목</h1>");
    }

    @Test
    @DisplayName("H1 이 아닌 헤딩으로 시작하면 지우지 않는다")
    void H2_시작은_유지() {
        assertThat(renderer.toHtml("## 개요\n\n내용.")).contains("<h2>개요</h2>");
    }

    @Test
    @DisplayName("제목이 빈 H1 도 그 줄만 지운다 - 다음 줄 본문을 삼키면 안 된다")
    void 빈_제목_H1() {
        // '#' 뒤 공백을 \s 로 받으면 개행까지 삼켜 "첫 줄 본문." 이 함께 지워진다
        assertThat(renderer.toHtml("# \n첫 줄 본문.")).contains("<p>첫 줄 본문.</p>");
    }

    @Test
    @DisplayName("헤딩·목록·코드블록을 HTML 로 옮긴다")
    void 기본_문법_변환() {
        String html = renderer.toHtml("""
                # 제목

                ## 개요

                - 첫째
                - 둘째

                1. 하나

                ```java
                int a = 1;
                ```
                """);

        assertThat(html).contains("<h2>개요</h2>");
        assertThat(html).contains("<ul>").contains("<li>첫째</li>");
        assertThat(html).contains("<ol>");
        assertThat(html).contains("<pre><code").contains("int a = 1;");
    }

    @Test
    @DisplayName("마크다운 표를 <table> 로 옮긴다 - 기본 구성은 표를 변환하지 않아 확장을 켰다")
    void 표_변환() {
        String html = renderer.toHtml("""
                # 제목

                | 항목 | 설명 |
                | --- | --- |
                | ID | 식별자 |
                """);

        assertThat(html).contains("<table>");
        assertThat(html).contains("<th>항목</th>");
        assertThat(html).contains("<td>ID</td>");
    }

    @Test
    @DisplayName("생 HTML 은 escape 한다 - LLM 출력을 신뢰 경계 안에 넣지 않는다")
    void 생_HTML_escape() {
        String html = renderer.toHtml("""
                # 제목

                <script>alert(1)</script>
                """);

        assertThat(html).doesNotContain("<script>");
        assertThat(html).contains("&lt;script&gt;");
    }

    @Test
    @DisplayName("제목 한 줄뿐인 본문은 빈 문자열이 된다 - 저장할 내용이 없다는 신호")
    void 제목만_있으면_빈_결과() {
        assertThat(renderer.toHtml("# 요구사항 명세서")).isEmpty();
        assertThat(renderer.toHtml("# 요구사항 명세서\n\n")).isEmpty();
    }

    @Test
    @DisplayName("빈 입력과 null 은 빈 문자열이다")
    void 빈_입력() {
        assertThat(renderer.toHtml(null)).isEmpty();
        assertThat(renderer.toHtml("")).isEmpty();
        assertThat(renderer.toHtml("   \n  ")).isEmpty();
    }
}
