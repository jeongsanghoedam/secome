import type { DocumentCategory, DocumentSummary, TreeNode } from '@/hooks/useDocuments';

/** 폴더 하나의 표시 정보. path 는 최상위부터의 경로("기획 / 2분기") */
export interface FolderEntry {
  id: string;
  name: string;
  /** 이 폴더가 담긴 상위 경로. 최상위면 빈 문자열 */
  path: string;
}

/** 검색 결과 한 줄(문서). 카테고리는 목록에서, 경로는 트리에서 온다 */
export interface DocumentEntry {
  id: string;
  title: string;
  category: DocumentCategory;
  updatedAt: string;
  path: string;
}

export interface SearchResult {
  folders: FolderEntry[];
  documents: DocumentEntry[];
  /** 키워드까지만 적용한 카테고리별 개수 — 셀렉터가 "이 검색어에 몇 건"을 보여준다 */
  categoryCounts: Record<DocumentCategory, number>;
}

const EMPTY_COUNTS: Record<DocumentCategory, number> = {
  PLANNING: 0,
  MEETING_NOTE: 0,
  SPECIFICATION: 0,
  RETROSPECTIVE: 0,
  OTHER: 0,
};

/**
 * 폴더 id → 이름·경로 색인.
 *
 * 문서 목록 API 는 folderId 만 주므로(경로는 상세 조회에만 있다) 트리를 한 번 훑어
 * 만들어 둔다. 검색 결과는 같은 제목이 여러 폴더에 있을 수 있어 경로가 없으면 구분이 안 된다.
 */
export function buildFolderIndex(tree: TreeNode[]): Map<string, FolderEntry> {
  const index = new Map<string, FolderEntry>();

  const walk = (nodes: TreeNode[], trail: string[]) => {
    for (const node of nodes) {
      if (node.type !== 'FOLDER') continue;
      index.set(node.id, { id: node.id, name: node.title, path: trail.join(' / ') });
      walk(node.children, [...trail, node.title]);
    }
  };

  walk(tree, []);
  return index;
}

/** 공백으로 끊고 소문자로 맞춘다. 빈 검색어는 빈 배열 = "모두 통과" */
export function tokenize(keyword: string): string[] {
  return keyword.trim().toLowerCase().split(/\s+/).filter(Boolean);
}

/**
 * 토큰을 **모두** 포함하면 맞다(AND). "회의 규칙"으로 '회의 규칙'과 '규칙 - 회의'가 함께 잡힌다 —
 * 순서를 지키게 하면(부분 문자열 한 번) 후자를 놓친다.
 */
export function matchesTokens(text: string, tokens: string[]): boolean {
  const haystack = text.toLowerCase();
  return tokens.every((token) => haystack.includes(token));
}

/**
 * 문서·폴더를 제목으로 걸러 낸다.
 *
 * 폴더는 카테고리가 없으므로 카테고리를 고른 순간 결과에서 빠진다 — 카테고리로 좁히는 사람은
 * 문서를 찾는 중이다. 문서는 최근 수정 순, 폴더는 이름 순으로 세운다.
 *
 * <p>디바운스를 두지 않는다. 네트워크가 아니라 이미 받아 둔 배열을 훑는 일이라
 * 입력마다 계산해도 사람이 느낄 비용이 없다(문서 수백 건 규모).
 */
export function searchDocuments({
  tree,
  documents,
  keyword,
  category,
}: {
  tree: TreeNode[];
  documents: DocumentSummary[];
  keyword: string;
  /** null = 전체 */
  category: DocumentCategory | null;
}): SearchResult {
  const tokens = tokenize(keyword);
  const folderIndex = buildFolderIndex(tree);

  const matched = documents.filter((document) => matchesTokens(document.title, tokens));

  const categoryCounts = { ...EMPTY_COUNTS };
  for (const document of matched) {
    // 서버가 새 카테고리를 추가해도 여기서 터지지 않게 한다
    if (document.category in categoryCounts) categoryCounts[document.category] += 1;
  }

  /** 문서가 담긴 폴더까지의 전체 경로. 최상위 문서는 빈 문자열 */
  const fullPath = (folderId: string | null) => {
    const folder = folderId ? folderIndex.get(folderId) : undefined;
    if (!folder) return '';
    return folder.path ? `${folder.path} / ${folder.name}` : folder.name;
  };

  return {
    folders: category
      ? []
      : [...folderIndex.values()]
          .filter((folder) => matchesTokens(folder.name, tokens))
          .sort((a, b) => a.name.localeCompare(b.name, 'ko')),
    documents: matched
      .filter((document) => !category || document.category === category)
      .map((document) => ({
        id: document.id,
        title: document.title,
        category: document.category,
        updatedAt: document.updatedAt,
        path: fullPath(document.folderId),
      }))
      .sort((a, b) => Date.parse(b.updatedAt) - Date.parse(a.updatedAt)),
    categoryCounts,
  };
}

/** 하이라이트용 조각. hit 인 조각만 강조해 그린다 */
export interface TextPart {
  text: string;
  hit: boolean;
}

/**
 * 토큰이 맞은 구간을 잘라 낸다. 겹치는 구간은 하나로 합친다 —
 * "회의 의록"처럼 토큰이 겹치면 조각이 쪼개져 같은 글자가 두 번 그려진다.
 */
export function splitHighlight(text: string, tokens: string[]): TextPart[] {
  if (tokens.length === 0) return [{ text, hit: false }];

  const lower = text.toLowerCase();
  const ranges: [number, number][] = [];
  for (const token of tokens) {
    let from = lower.indexOf(token);
    while (from !== -1) {
      ranges.push([from, from + token.length]);
      from = lower.indexOf(token, from + 1);
    }
  }
  if (ranges.length === 0) return [{ text, hit: false }];

  ranges.sort((a, b) => a[0] - b[0]);
  const merged: [number, number][] = [ranges[0]];
  for (const [start, end] of ranges.slice(1)) {
    const last = merged[merged.length - 1];
    if (start <= last[1]) last[1] = Math.max(last[1], end);
    else merged.push([start, end]);
  }

  const parts: TextPart[] = [];
  let cursor = 0;
  for (const [start, end] of merged) {
    if (start > cursor) parts.push({ text: text.slice(cursor, start), hit: false });
    parts.push({ text: text.slice(start, end), hit: true });
    cursor = end;
  }
  if (cursor < text.length) parts.push({ text: text.slice(cursor), hit: false });
  return parts;
}
