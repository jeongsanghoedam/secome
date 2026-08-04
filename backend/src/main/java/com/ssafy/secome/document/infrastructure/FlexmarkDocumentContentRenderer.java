package com.ssafy.secome.document.infrastructure;

import com.ssafy.secome.document.application.DocumentContentRenderer;
import com.vladsch.flexmark.ext.tables.TablesExtension;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.MutableDataSet;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

// flexmark 로 마크다운을 문서 본문 HTML 로 옮긴다.
// 기본 구성이 우리 요구와 두 군데 다르다 — 표 확장과 HTML escape 를 아래에서 명시한다.
@Component
public class FlexmarkDocumentContentRenderer implements DocumentContentRenderer {

    // 맨 앞의 H1 한 줄만 지운다. 앞선 빈 줄은 건너뛰고, '#' 뒤 공백이 있어야 H1 이라
    // '#태그' 같은 줄은 걸리지 않는다. 그 공백은 같은 줄 것만([^\S\n]) 받는다 — \s 로 두면
    // 제목이 빈 H1("# \n")에서 개행까지 삼켜 다음 줄 본문을 지운다.
    // 본문 중간의 H1 은 사용자가 쓴 소제목일 수 있어 남긴다.
    private static final Pattern LEADING_H1 = Pattern.compile("^\\s*#[^\\S\\n]+[^\\n]*(\\n|$)");

    private final Parser parser;
    private final HtmlRenderer renderer;

    public FlexmarkDocumentContentRenderer() {
        MutableDataSet options = new MutableDataSet()
                // 표는 별도 확장이다. 켜지 않으면 마크다운 표가 문단 텍스트로 뭉개진다.
                // 프론트가 TipTap 표 확장을 쓰기로 해서 <table> 로 저장하면 그대로 편집된다.
                .set(Parser.EXTENSIONS, List.of(TablesExtension.create()))
                // 기본값 false 면 AI 마크다운에 섞인 생 HTML 이 그대로 통과한다.
                // LLM 출력을 신뢰 경계 안에 넣지 않는다.
                .set(HtmlRenderer.ESCAPE_HTML, true);

        // Parser·HtmlRenderer 는 만들고 나면 상태가 없어 재사용해도 된다.
        this.parser = Parser.builder(options).build();
        this.renderer = HtmlRenderer.builder(options).build();
    }

    @Override
    public String toHtml(String markdown) {
        if (markdown == null) {
            return "";
        }
        String body = LEADING_H1.matcher(markdown).replaceFirst("");
        // 앞뒤 공백을 털어 "제목뿐인 본문"이 정확히 빈 문자열이 되게 한다. 부르는 쪽이 그걸로
        // 저장할 내용이 없음을 판정한다.
        return renderer.render(parser.parse(body)).trim();
    }
}
