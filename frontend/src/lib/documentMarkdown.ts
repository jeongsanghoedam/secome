import type { Node as ProseMirrorNode } from '@tiptap/pm/model';
import { Marked } from 'marked';
import { defaultMarkdownSerializer, MarkdownSerializer } from 'prosemirror-markdown';

/**
 * 문서·회의록 본문의 저장 포맷은 마크다운 하나다 (ADR 0017).
 * 입력은 tiptap WYSIWYG 를 유지하므로 이 파일이 양방향 경계 전부다:
 * 저장 직전 직렬화(tiptap → md)와 편집·보기 로드(md → tiptap 이 먹는 HTML).
 *
 * 직렬화기는 저장 시점 버그가 곧 문서 훼손인 정합성-치명 계층이다 —
 * 왕복 테스트(documentMarkdown.test.ts)가 함께 다닌다. 에디터 스키마에
 * 노드/마크를 추가하면 반드시 여기 스펙과 테스트를 같이 늘린다.
 */

// prosemirror-markdown 기본 스펙을 tiptap 노드/마크 이름으로 옮겨 단다.
// 문서 스키마(editorExtensions)에 있는 것만 — 스펙에 없는 노드가 문서에 들어오면
// 직렬화가 던지므로, 스키마 확장 누락을 조용히 삼키지 않고 즉시 드러낸다.
const serializer = new MarkdownSerializer(
  {
    paragraph: defaultMarkdownSerializer.nodes.paragraph,
    text: defaultMarkdownSerializer.nodes.text,
    heading: defaultMarkdownSerializer.nodes.heading,
    blockquote: defaultMarkdownSerializer.nodes.blockquote,
    bulletList: defaultMarkdownSerializer.nodes.bullet_list,
    orderedList: defaultMarkdownSerializer.nodes.ordered_list,
    listItem: defaultMarkdownSerializer.nodes.list_item,
    horizontalRule: defaultMarkdownSerializer.nodes.horizontal_rule,
    hardBreak: defaultMarkdownSerializer.nodes.hard_break,
    // 기본 스펙은 언어를 attrs.params 에서 읽지만 tiptap 은 attrs.language 에 둔다.
    // ponytail: 내용에 ``` 가 든 코드블록은 펜스가 깨진다 — 필요해지면 기본 스펙처럼 펜스를 늘린다.
    codeBlock: (state, node) => {
      state.write('```' + (node.attrs.language ?? '') + '\n');
      state.text(node.textContent, false);
      state.ensureNewLine();
      state.write('```');
      state.closeBlock(node);
    },
  },
  {
    // link·code 는 기본 스펙 이름 그대로 tiptap 과 일치한다.
    ...defaultMarkdownSerializer.marks,
    bold: defaultMarkdownSerializer.marks.strong,
    italic: defaultMarkdownSerializer.marks.em,
    strike: { open: '~~', close: '~~', mixable: true, expelEnclosingWhitespace: true },
  },
);

/** 저장 직전에 부른다. tiptap 문서를 마크다운으로. */
export function serializeDocumentMarkdown(doc: ProseMirrorNode): string {
  return serializer.serialize(doc).trim();
}

// 전역 marked 를 오염시키지 않도록 인스턴스를 쓴다.
const parser = new Marked();
parser.use({
  renderer: {
    heading({ tokens, depth }) {
      // 헤딩은 스키마 범위(h2~h4)로 "조인다" — 강등이 아니라 클램프다.
      // ## ↔ h2, ### ↔ h3, #### ↔ h4 가 그대로 보존돼야 저장-로드 왕복이 안정된다.
      // 스키마 밖 레벨만 접는다: #(AI 가 제목 습관으로 남긴 것) → h2, ##### 이하 → h4.
      const level = Math.min(Math.max(depth, 2), 4);
      return `<h${level}>${this.parser.parseInline(tokens)}</h${level}>`;
    },
  },
});

/** 편집·보기 로드에서 부른다. 저장된 마크다운을 tiptap 이 먹는 HTML 로. */
export function markdownToEditorHtml(markdown: string): string {
  return parser.parse(markdown, { async: false }) as string;
}
