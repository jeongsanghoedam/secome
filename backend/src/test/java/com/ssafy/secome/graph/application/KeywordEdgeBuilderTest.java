package com.ssafy.secome.graph.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.graph.application.KeywordEdgeBuilder.KeywordPair;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class KeywordEdgeBuilderTest {

    @Test
    @DisplayName("공통 키워드 2개 이상인 쌍만 후보가 된다")
    void 최소_공통_키워드() {
        Map<String, Set<String>> keywords = Map.of(
                "doc:a", Set.of("로그인", "토큰", "인증"),
                "doc:b", Set.of("로그인", "토큰", "결제"),
                "doc:c", Set.of("로그인", "회고"));

        List<KeywordPair> pairs = KeywordEdgeBuilder.build(keywords, Set.of());

        assertThat(pairs).containsExactly(new KeywordPair("doc:a", "doc:b", 2));
    }

    @Test
    @DisplayName("이미 다른 엣지로 이어진 쌍은 제외한다")
    void 기존_엣지_제외() {
        Map<String, Set<String>> keywords = Map.of(
                "doc:a", Set.of("로그인", "토큰"),
                "doc:b", Set.of("로그인", "토큰"));

        List<KeywordPair> pairs = KeywordEdgeBuilder.build(
                keywords, Set.of(KeywordEdgeBuilder.pairKey("doc:a", "doc:b")));

        assertThat(pairs).isEmpty();
    }

    @Test
    @DisplayName("너무 흔한 키워드(20개 초과 노드 공유)는 후보 계산에서 뺀다")
    void 흔한_키워드_제외() {
        // 25개 노드가 "공통"을 공유 — 이 키워드만으로는 쌍이 만들어지면 안 된다
        Map<String, Set<String>> keywords = IntStream.range(0, 25).boxed()
                .collect(Collectors.toMap(i -> "doc:" + i, i -> Set.of("공통")));

        assertThat(KeywordEdgeBuilder.build(keywords, Set.of())).isEmpty();
    }

    @Test
    @DisplayName("pairKey 는 순서와 무관하게 같다")
    void 쌍_키_정규화() {
        assertThat(KeywordEdgeBuilder.pairKey("doc:b", "doc:a"))
                .isEqualTo(KeywordEdgeBuilder.pairKey("doc:a", "doc:b"));
    }
}
