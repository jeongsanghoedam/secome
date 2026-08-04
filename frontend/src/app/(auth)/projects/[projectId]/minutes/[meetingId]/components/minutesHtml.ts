import { marked } from 'marked';

/**
 * 회의록 본문을 tiptap 이 먹을 수 있는 HTML 로 바꾼다.
 *
 * AI 가 생성한 직후의 본문은 마크다운이고, 사용자가 한 번이라도 수정하면
 * tiptap 이 직렬화한 HTML 이 저장된다 — 그래서 형식을 보고 분기한다.
 * HTML 은 항상 태그로 시작하므로 첫 글자로 충분히 가른다.
 *
 * 헤딩은 한 단계씩 내린다(h1→h2 … 하한 h4). 문서 에디터의 스키마
 * (documentExtensions, h2~h4)와 .tiptap 스타일을 그대로 재사용하기 위해서다.
 */
marked.use({
  renderer: {
    heading({ tokens, depth }) {
      const level = Math.min(depth + 1, 4);
      return `<h${level}>${this.parser.parseInline(tokens)}</h${level}>`;
    },
  },
});

export function minutesContentToHtml(content: string): string {
  if (content.trimStart().startsWith('<')) return content;
  return marked.parse(content, { async: false });
}
