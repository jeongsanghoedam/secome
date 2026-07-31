import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';

import { api } from '@/lib/api';

export type DocumentCategory =
  | 'PLANNING'
  | 'MEETING_NOTE'
  | 'SPECIFICATION'
  | 'RETROSPECTIVE'
  | 'OTHER';

export const DOCUMENT_CATEGORY_LABELS: Record<DocumentCategory, string> = {
  PLANNING: '기획 문서',
  MEETING_NOTE: '회의록',
  SPECIFICATION: '명세서',
  RETROSPECTIVE: '회고',
  OTHER: '기타',
};

export interface TreeNode {
  type: 'FOLDER' | 'DOCUMENT';
  id: string;
  title: string;
  folderId: string | null;
  children: TreeNode[];
}

export interface DocumentDetail {
  id: string;
  projectId: number;
  category: DocumentCategory;
  folderId: string | null;
  title: string;
  content: string;
  authorId: number;
  createdAt: string;
  updatedAt: string;
}

export interface FolderSuggestion {
  id: string;
  name: string;
  path: string[];
}

export const DOC_ERROR_MESSAGES: Record<string, string> = {
  DOC_001: '문서를 찾을 수 없습니다.',
  DOC_002: '문서 작성자만 수정·삭제할 수 있습니다.',
  DOC_003: '유효하지 않은 문서 카테고리입니다.',
  DOC_004: '프로젝트 멤버가 아닙니다.',
  DOC_005: '회의 참고 문서로 등록되어 있어 삭제할 수 없습니다. 회의에서 먼저 제거해주세요.',
  FOLDER_001: '상위 폴더를 찾을 수 없습니다.',
  FOLDER_002: '프로젝트 멤버가 아닙니다.',
  COMMON_001: '입력값이 올바르지 않습니다.',
};

/** 트리에서 folderId 까지의 폴더 체인(최상위 → 자신 순). 없으면 null */
export function folderChain(
  nodes: TreeNode[],
  folderId: string,
  trail: { id: string; name: string }[] = [],
): { id: string; name: string }[] | null {
  for (const node of nodes) {
    if (node.type !== 'FOLDER') continue;
    const next = [...trail, { id: node.id, name: node.title }];
    if (node.id === folderId) return next;
    const found = folderChain(node.children, folderId, next);
    if (found) return found;
  }
  return null;
}

export const TREE_QUERY_KEY = (projectId: string | number) => ['project', projectId, 'tree'];
export const DOCUMENT_QUERY_KEY = (documentId: string) => ['document', documentId];

export const useProjectTree = (projectId: string | undefined) => {
  return useQuery({
    queryKey: TREE_QUERY_KEY(projectId ?? ''),
    queryFn: async () => {
      const data = await api.get<TreeNode[]>(`/api/projects/${projectId}/tree`);
      return Array.isArray(data) ? data : [];
    },
    enabled: !!projectId,
  });
};

export const useDocument = (documentId: string | undefined) => {
  return useQuery({
    queryKey: DOCUMENT_QUERY_KEY(documentId ?? ''),
    queryFn: () => api.get<DocumentDetail>(`/api/documents/${documentId}`),
    enabled: !!documentId,
    retry: false,
  });
};

/**
 * 폴더 이름 앞부분 일치 검색. 입력값은 내부에서 디바운싱된다.
 * 백엔드 미구현 상태라 실패할 수 있다 — 호출부는 data ?? [] 로 조용히 흡수하고 토스트를 띄우지 않는다.
 */
export const useFolderSearch = (
  projectId: string,
  keyword: string,
  parentId: string | null,
  debounceMs = 300,
) => {
  const trimmed = keyword.trim();
  const [debounced, setDebounced] = useState(trimmed);

  useEffect(() => {
    const timer = setTimeout(() => setDebounced(trimmed), debounceMs);
    return () => clearTimeout(timer);
  }, [trimmed, debounceMs]);

  return useQuery({
    queryKey: ['project', projectId, 'folders', parentId ?? 'root', debounced],
    queryFn: async () => {
      const query = new URLSearchParams({ keyword: debounced });
      if (parentId) query.set('parentId', parentId);
      const data = await api.get<FolderSuggestion[]>(
        `/api/projects/${projectId}/folders?${query.toString()}`,
      );
      return Array.isArray(data) ? data : [];
    },
    enabled: debounced.length > 0,
    placeholderData: keepPreviousData,
    retry: false,
    staleTime: 30_000,
  });
};
