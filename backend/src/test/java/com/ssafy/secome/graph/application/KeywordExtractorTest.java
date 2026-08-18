package com.ssafy.secome.graph.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class KeywordExtractorTest {

    @Test
    @DisplayName("빈도가 높은 명사성 토큰을 뽑는다")
    void 기본_추출() {
        String text = "로그인 기능은 토큰을 발급한다. 토큰 만료 시 토큰을 재발급한다.";
        assertThat(KeywordExtractor.extract("로그인 설계", text, 5))
                .contains("토큰", "로그인");
    }

    @Test
    @DisplayName("제목 토큰은 본문 1회 등장보다 우선한다")
    void 제목_가중() {
        // "결제"는 제목에만(×3), "취소"는 본문에 2회 — 제목 토큰이 더 앞선다
        String text = "취소 처리와 취소 알림";
        assertThat(KeywordExtractor.extract("결제 모듈", text, 1)).containsExactly("결제");
    }

    @Test
    @DisplayName("조사가 붙은 토큰은 어간으로 접힌다")
    void 조사_제거() {
        assertThat(KeywordExtractor.tokenize("토큰을 토큰이 토큰에서")).containsExactly("토큰", "토큰", "토큰");
    }

    @Test
    @DisplayName("두 글자 미만·불용어는 버린다")
    void 필터() {
        assertThat(KeywordExtractor.tokenize("이 앱 그리고 저것")).containsExactly("저것");
    }

    @Test
    @DisplayName("두 글자 한글 토큰에서는 조사를 떼지 않는다")
    void 짧은_토큰_보호() {
        // "회의"의 "의"를 조사로 오인해 "회"로 만들면 안 된다
        assertThat(KeywordExtractor.stripJosa("회의")).isEqualTo("회의");
        assertThat(KeywordExtractor.stripJosa("회의의")).isEqualTo("회의");
    }
}
