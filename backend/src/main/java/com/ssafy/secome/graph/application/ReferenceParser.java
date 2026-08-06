package com.ssafy.secome.graph.application;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 본문에서 다른 문서를 가리키는 흔적([[제목]], 내부 링크)을 찾는다. */
public final class ReferenceParser {

    private static final Pattern WIKI_LINK = Pattern.compile("\\[\\[([^\\[\\]]+)]]");
    // 본문 저장 포맷은 마크다운이다(ADR 0017) — 링크는 `[텍스트](경로)` 형태다.
    // 절대/상대 URL 모두 경로 안의 UUID 조각만 보면 된다.
    private static final Pattern DOCUMENT_LINK = Pattern.compile(
            "]\\([^)]*/documents/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}"
                    + "-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})\\)");

    private ReferenceParser() {
    }

    /** 평문 속 [[제목]] 을 정규화된 제목 집합으로 돌려준다. */
    public static Set<String> wikiTitles(String plainText) {
        if (plainText == null || plainText.isBlank()) {
            return Set.of();
        }
        // prosemirror-markdown 직렬화기가 저장 시 [ ] 를 무조건 \[ \] 로 이스케이프한다
        // (링크 문법으로 오인하지 않기 위해서) — 매칭 전에 되돌린다.
        String unescaped = plainText.replace("\\[", "[").replace("\\]", "]");
        Set<String> titles = new HashSet<>();
        Matcher matcher = WIKI_LINK.matcher(unescaped);
        while (matcher.find()) {
            String title = normalizeTitle(matcher.group(1));
            if (!title.isBlank()) {
                titles.add(title);
            }
        }
        return titles;
    }

    /** 원본 마크다운의 내부 문서 링크(`[텍스트](경로)`)에서 대상 문서 UUID 를 뽑는다. */
    public static Set<UUID> linkedDocumentIds(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return Set.of();
        }
        Set<UUID> ids = new HashSet<>();
        Matcher matcher = DOCUMENT_LINK.matcher(markdown);
        while (matcher.find()) {
            ids.add(UUID.fromString(matcher.group(1)));
        }
        return ids;
    }

    /** 제목 비교 키. 문서 제목과 [[제목]] 양쪽을 같은 방식으로 정규화해야 매칭이 된다. */
    public static String normalizeTitle(String title) {
        return title == null ? "" : title.trim().replaceAll("\\s+", " ").toLowerCase();
    }
}
