import { describe, expect, it } from 'vitest';

import type { DocumentSummary, TreeNode } from '@/hooks/useDocuments';

import {
  buildFolderIndex,
  matchesTokens,
  searchDocuments,
  splitHighlight,
  tokenize,
} from './documentSearch';

const folder = (id: string, title: string, children: TreeNode[] = []): TreeNode => ({
  type: 'FOLDER',
  id,
  title,
  folderId: null,
  children,
});
const doc = (id: string, title: string, folderId: string | null): TreeNode => ({
  type: 'DOCUMENT',
  id,
  title,
  folderId,
  children: [],
});

/** 기획 / 2분기 밑에 문서 하나, 최상위에 문서 하나 */
const TREE: TreeNode[] = [
  folder('f1', '기획', [folder('f2', '2분기', [doc('d1', '릴리스 계획', 'f2')])]),
  doc('d2', '회의 규칙', null),
];

const summary = (
  id: string,
  title: string,
  category: DocumentSummary['category'],
  folderId: string | null,
  updatedAt: string,
): DocumentSummary => ({
  id,
  projectId: 1,
  category,
  title,
  authorId: 1,
  folderId,
  createdAt: updatedAt,
  updatedAt,
});

const DOCUMENTS: DocumentSummary[] = [
  summary('d1', '릴리스 계획', 'PLANNING', 'f2', '2026-08-01T00:00:00Z'),
  summary('d2', '회의 규칙', 'OTHER', null, '2026-08-05T00:00:00Z'),
  summary('d3', '규칙 - 회의 진행', 'PLANNING', 'f1', '2026-08-03T00:00:00Z'),
];

describe('buildFolderIndex', () => {
  it('폴더마다 상위 경로를 만든다', () => {
    const index = buildFolderIndex(TREE);
    expect(index.get('f1')).toEqual({ id: 'f1', name: '기획', path: '' });
    expect(index.get('f2')).toEqual({ id: 'f2', name: '2분기', path: '기획' });
    // 문서는 색인에 넣지 않는다
    expect(index.has('d1')).toBe(false);
  });
});

describe('tokenize · matchesTokens', () => {
  it('공백으로 끊고 대소문자를 무시한다', () => {
    expect(tokenize('  API  명세 ')).toEqual(['api', '명세']);
    expect(tokenize('')).toEqual([]);
  });

  it('토큰을 모두 포함해야 맞다 — 순서는 상관없다', () => {
    expect(matchesTokens('규칙 - 회의 진행', ['회의', '규칙'])).toBe(true);
    expect(matchesTokens('회의 규칙', ['회의', '문서'])).toBe(false);
    // 빈 검색어는 전부 통과
    expect(matchesTokens('아무거나', [])).toBe(true);
  });
});

describe('searchDocuments', () => {
  it('제목이 맞는 문서·폴더를 함께 찾고 경로를 붙인다', () => {
    const result = searchDocuments({
      tree: TREE,
      documents: DOCUMENTS,
      keyword: '계획',
      category: null,
    });
    expect(result.documents.map((d) => [d.title, d.path])).toEqual([
      ['릴리스 계획', '기획 / 2분기'],
    ]);
    expect(result.folders).toEqual([]);
  });

  it('폴더 이름도 검색한다', () => {
    const result = searchDocuments({
      tree: TREE,
      documents: DOCUMENTS,
      keyword: '기획',
      category: null,
    });
    expect(result.folders.map((f) => f.name)).toEqual(['기획']);
  });

  it('문서는 최근 수정 순이다', () => {
    const result = searchDocuments({
      tree: TREE,
      documents: DOCUMENTS,
      keyword: '',
      category: null,
    });
    expect(result.documents.map((d) => d.id)).toEqual(['d2', 'd3', 'd1']);
  });

  it('카테고리를 고르면 그 카테고리만 남고 폴더는 빠진다', () => {
    const result = searchDocuments({
      tree: TREE,
      documents: DOCUMENTS,
      keyword: '',
      category: 'PLANNING',
    });
    expect(result.documents.map((d) => d.id)).toEqual(['d3', 'd1']);
    expect(result.folders).toEqual([]);
  });

  it('개수는 카테고리 필터 전(키워드까지만) 기준이다 — 고르기 전에 몇 건인지 보여준다', () => {
    const result = searchDocuments({
      tree: TREE,
      documents: DOCUMENTS,
      keyword: '회의',
      category: 'PLANNING',
    });
    expect(result.categoryCounts.PLANNING).toBe(1);
    expect(result.categoryCounts.OTHER).toBe(1);
    // 화면에는 고른 카테고리만 남는다
    expect(result.documents.map((d) => d.id)).toEqual(['d3']);
  });

  it('최상위 문서의 경로는 빈 문자열이다', () => {
    const result = searchDocuments({
      tree: TREE,
      documents: DOCUMENTS,
      keyword: '규칙',
      category: null,
    });
    expect(result.documents.find((d) => d.id === 'd2')?.path).toBe('');
  });
});

describe('splitHighlight', () => {
  it('맞은 구간만 hit 으로 쪼갠다', () => {
    expect(splitHighlight('회의 규칙', ['규칙'])).toEqual([
      { text: '회의 ', hit: false },
      { text: '규칙', hit: true },
    ]);
  });

  it('겹치는 구간은 하나로 합친다 — 같은 글자를 두 번 그리지 않는다', () => {
    expect(splitHighlight('회의록', ['회의', '의록'])).toEqual([{ text: '회의록', hit: true }]);
  });

  it('검색어가 없으면 통째로 한 조각이다', () => {
    expect(splitHighlight('회의 규칙', [])).toEqual([{ text: '회의 규칙', hit: false }]);
  });
});
