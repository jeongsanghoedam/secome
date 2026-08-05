package com.ssafy.secome.graph.application;

/** TipTap 이 만드는 정형 HTML 을 평문으로 바꾼다. 파서 라이브러리 없이 정규식으로 충분한 범위만 다룬다. */
public final class HtmlTextExtractor {

    private HtmlTextExtractor() {
    }

    /** 태그 제거 + 대표 엔티티 복원. 태그 자리를 공백으로 바꿔 앞뒤 단어가 붙지 않게 한다. */
    public static String toPlainText(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        String text = html
                .replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
                .replaceAll("<[^>]+>", " ");
        // &amp; 는 반드시 마지막 — 먼저 풀면 "&amp;lt;" 가 "<" 로 이중 복원된다
        text = text
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&amp;", "&");
        return text.replaceAll("\\s+", " ").trim();
    }
}
