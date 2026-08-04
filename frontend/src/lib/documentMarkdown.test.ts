import { getSchema } from '@tiptap/core';
import { DOMParser as ProseMirrorDOMParser } from '@tiptap/pm/model';
import { describe, expect, it } from 'vitest';

import { documentExtensions } from '@/app/(auth)/projects/[projectId]/documents/editorExtensions';

import { markdownToEditorHtml, serializeDocumentMarkdown } from './documentMarkdown';

/**
 * 왕복 검증 — 직렬화기는 저장 시점 버그가 곧 문서 훼손인 계층이라(ADR 0017)
 * 이 테스트가 직렬화 스펙과 함께 다닌다. 스키마에 노드/마크를 추가하면 케이스도 추가한다.
 *
 * 불변식 두 가지:
 * 1. 보존: 마크다운을 로드(md→에디터)했다가 저장(에디터→md)해도 문서 내용이 같다.
 * 2. 안정: 한 번 저장된 마크다운은 다시 로드-저장해도 글자 하나 변하지 않는다 (드리프트 금지).
 */

const schema = getSchema(documentExtensions);

/** 로드 경로 재현: md → HTML → tiptap 문서 */
function parseMarkdown(markdown: string) {
  const container = document.createElement('div');
  container.innerHTML = markdownToEditorHtml(markdown);
  return ProseMirrorDOMParser.fromSchema(schema).parse(container);
}

/** 저장-로드 한 사이클 */
function roundTrip(markdown: string): string {
  return serializeDocumentMarkdown(parseMarkdown(markdown));
}

const SAMPLES: Record<string, string> = {
  헤딩과_문단: '## 회의 개요\n\n이번 스프린트 범위를 정리한다.\n\n### 세부 항목\n\n내용.',
  인라인_마크: '**굵게**와 *기울임*과 ~~취소선~~과 `코드`를 섞는다.',
  링크: '[API 명세서](https://example.com/spec)를 참고한다.',
  불릿_목록: '- 첫 항목\n\n- 둘째 항목\n\n- 셋째 항목',
  순서_목록: '1. 하나\n\n2. 둘\n\n3. 셋',
  코드블록: '```ts\nconst x = 1;\nconst y = 2;\n```',
  인용: '> 지난 회의에서 합의한 내용이다.',
  수평선: '위 문단\n\n---\n\n아래 문단',
  특수문자_이스케이프: '수식 2 \\* 3 = 6 과 밑줄\\_변수\\_이름을 글자 그대로 쓴다.',
};

describe('documentMarkdown 왕복', () => {
  it.each(Object.entries(SAMPLES))('%s: 로드-저장을 거쳐도 문서 내용이 보존된다', (_, markdown) => {
    const doc = parseMarkdown(markdown);
    const reloaded = parseMarkdown(serializeDocumentMarkdown(doc));
    expect(reloaded.toJSON()).toEqual(doc.toJSON());
  });

  it.each(Object.entries(SAMPLES))('%s: 저장된 마크다운은 재저장해도 변하지 않는다', (_, markdown) => {
    const once = roundTrip(markdown);
    expect(roundTrip(once)).toBe(once);
  });

  it('헤딩은 스키마 범위로 조여진다 — h2~h4 는 보존, 밖은 클램프', () => {
    // ## ↔ h2 왕복 보존 (강등이 아니라 클램프여야 드리프트가 없다)
    expect(roundTrip('## 제목')).toBe('## 제목');
    expect(roundTrip('#### 제목')).toBe('#### 제목');
    // AI 가 제목 습관으로 남긴 # 은 h2 로, 스키마 밖 ##### 는 h4 로
    expect(roundTrip('# 제목')).toBe('## 제목');
    expect(roundTrip('##### 제목')).toBe('#### 제목');
  });

  it('사용자가 글자로 친 마크다운 문법은 글자 그대로 살아남는다', () => {
    // 채팅에서 겪은 이스케이프 문제의 문서판 검증 — WYSIWYG 에선 이스케이프가 올바른 동작이다
    const doc = parseMarkdown('수식 2 \\* 3 = 6');
    const text = doc.textContent;
    expect(text).toBe('수식 2 * 3 = 6');
    expect(parseMarkdown(serializeDocumentMarkdown(doc)).textContent).toBe(text);
  });

  it('코드블록 언어가 왕복에서 보존된다', () => {
    const md = '```ts\nconst x = 1;\n```';
    const doc = parseMarkdown(md);
    expect(doc.firstChild?.attrs.language).toBe('ts');
    expect(parseMarkdown(roundTrip(md)).firstChild?.attrs.language).toBe('ts');
  });

  it('빈 문서는 빈 문자열로 직렬화된다', () => {
    expect(roundTrip('')).toBe('');
  });
});
