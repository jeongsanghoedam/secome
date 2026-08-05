package com.ssafy.secome.graph.application;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 키워드 역색인으로 유사 문서 쌍을 찾는다. 전수(n²) 비교 대신 "키워드를 공유하는 쌍"만 센다. */
public final class KeywordEdgeBuilder {

    // 이보다 많은 노드가 공유하는 키워드는 구분력이 없다고 보고 버린다 (후보 폭발 방지 겸용)
    private static final int MAX_NODES_PER_KEYWORD = 20;
    // 이 개수 이상 겹쳐야 엣지 후보가 된다
    private static final int MIN_COMMON_KEYWORDS = 2;
    // 털뭉치(hairball) 방지 — 노드 하나가 갖는 KEYWORD 엣지 상한
    private static final int MAX_EDGES_PER_NODE = 5;

    private KeywordEdgeBuilder() {
    }

    /** 방향 없는 유사 쌍. commonCount 는 공유 키워드 개수 — weight 환산은 호출자 몫. */
    public record KeywordPair(String a, String b, int commonCount) {
    }

    /** alreadyLinked 에 든 쌍(pairKey 형식)은 이미 다른 엣지로 이어져 있어 후보에서 뺀다. */
    public static List<KeywordPair> build(Map<String, Set<String>> keywordsByNode, Set<String> alreadyLinked) {
        Map<String, List<String>> nodesByKeyword = invertedIndex(keywordsByNode);
        Map<String, Integer> commonCounts = countCommonKeywords(nodesByKeyword, alreadyLinked);
        return pickWithinNodeCap(commonCounts);
    }

    /** 키워드 → 그 키워드를 가진 노드들. */
    private static Map<String, List<String>> invertedIndex(Map<String, Set<String>> keywordsByNode) {
        Map<String, List<String>> nodesByKeyword = new HashMap<>();
        keywordsByNode.forEach((node, keywords) -> keywords.forEach(
                keyword -> nodesByKeyword.computeIfAbsent(keyword, k -> new ArrayList<>()).add(node)));
        return nodesByKeyword;
    }

    /** 키워드를 공유하는 쌍만 훑어 쌍별 공통 키워드 수를 센다. */
    private static Map<String, Integer> countCommonKeywords(
            Map<String, List<String>> nodesByKeyword, Set<String> alreadyLinked) {
        Map<String, Integer> commonCounts = new HashMap<>();
        for (List<String> nodes : nodesByKeyword.values()) {
            if (nodes.size() < 2 || nodes.size() > MAX_NODES_PER_KEYWORD) {
                continue;
            }
            for (int i = 0; i < nodes.size(); i++) {
                for (int j = i + 1; j < nodes.size(); j++) {
                    String key = pairKey(nodes.get(i), nodes.get(j));
                    if (!alreadyLinked.contains(key)) {
                        commonCounts.merge(key, 1, Integer::sum);
                    }
                }
            }
        }
        return commonCounts;
    }

    /** 겹침 많은 순으로 채택한다. 양쪽 다 상한을 넘긴 쌍만 버려서(kNN 합집합) 외톨이 노드를 남기지 않는다. */
    private static List<KeywordPair> pickWithinNodeCap(Map<String, Integer> commonCounts) {
        List<Map.Entry<String, Integer>> candidates = commonCounts.entrySet().stream()
                .filter(entry -> entry.getValue() >= MIN_COMMON_KEYWORDS)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .toList();

        Map<String, Integer> edgeCounts = new HashMap<>();
        List<KeywordPair> pairs = new ArrayList<>();
        for (Map.Entry<String, Integer> candidate : candidates) {
            String[] nodes = candidate.getKey().split("\\|", 2);
            if (edgeCounts.getOrDefault(nodes[0], 0) < MAX_EDGES_PER_NODE
                    || edgeCounts.getOrDefault(nodes[1], 0) < MAX_EDGES_PER_NODE) {
                edgeCounts.merge(nodes[0], 1, Integer::sum);
                edgeCounts.merge(nodes[1], 1, Integer::sum);
                pairs.add(new KeywordPair(nodes[0], nodes[1], candidate.getValue()));
            }
        }
        return pairs;
    }

    /** 방향 없는 쌍의 정규화 키. 노드 id("타입:UUID")에는 '|' 가 없어 안전하다. */
    public static String pairKey(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }
}
