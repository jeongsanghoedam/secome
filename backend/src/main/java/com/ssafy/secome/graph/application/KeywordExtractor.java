package com.ssafy.secome.graph.application;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** 형태소 분석기 없이 휴리스틱만으로 문서의 핵심 키워드를 뽑는다. 오탐보다 미탐을 감수하는 쪽. */
public final class KeywordExtractor {

    // 어느 문서에나 나와서 구분력이 없는 단어. 그래프에 오탐 엣지가 보이면 여기에 추가한다.
    private static final Set<String> STOPWORDS = Set.of(
            "그리고", "그래서", "하지만", "그런데", "때문", "대한", "위한", "통해", "관련", "경우",
            "이번", "지난", "오늘", "내일", "정리", "내용", "부분", "사용", "확인", "진행", "예정",
            "있습니다", "합니다", "했습니다", "있는", "하는", "되는", "된다", "한다",
            "the", "and", "for", "with", "this", "that", "from", "have", "was", "are", "not", "you");

    // 토큰 끝에 붙는 조사. 긴 것부터 떼야 "에서"가 "에"보다 먼저 걸린다 — 리스트 순서가 곧 우선순위.
    private static final List<String> JOSA_SUFFIXES = List.of(
            "에서는", "으로는", "이라는", "에게서",
            "에서", "으로", "라는", "부터", "까지", "처럼", "보다",
            "은", "는", "이", "가", "을", "를", "의", "에", "로", "와", "과", "도", "만");

    private static final Pattern TOKEN = Pattern.compile("[가-힣]+|[a-zA-Z][a-zA-Z0-9]*");

    private KeywordExtractor() {
    }

    /** 제목+본문에서 빈도 상위 키워드를 뽑는다. 제목 토큰은 등장 1회를 3회로 센다. */
    public static Set<String> extract(String title, String plainText, int limit) {
        Map<String, Integer> frequencies = new HashMap<>();
        tokenize(plainText).forEach(token -> frequencies.merge(token, 1, Integer::sum));
        tokenize(title).forEach(token -> frequencies.merge(token, 3, Integer::sum));

        return frequencies.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(limit)
                .map(Map.Entry::getKey)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** 조사 제거·불용어·길이 필터까지 끝난 토큰 목록. */
    static List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(text);
        while (matcher.find()) {
            String token = stripJosa(matcher.group().toLowerCase());
            if (token.length() >= 2 && !STOPWORDS.contains(token)) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    /** 3글자 이상 한글 토큰에서만 조사를 뗀다 — 2글자에서 떼면 "회의"의 "의"까지 지워버린다. */
    static String stripJosa(String token) {
        if (token.length() < 3 || !token.matches("[가-힣]+")) {
            return token;
        }
        for (String josa : JOSA_SUFFIXES) {
            if (token.endsWith(josa) && token.length() - josa.length() >= 2) {
                return token.substring(0, token.length() - josa.length());
            }
        }
        return token;
    }
}
