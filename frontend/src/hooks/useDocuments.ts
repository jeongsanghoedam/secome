import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
} from '@tanstack/react-query';
import { useCallback, useEffect, useRef, useState } from 'react';

import { toast } from '@/components/common';
import { ApiError, api } from '@/lib/api';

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
  /** 최상위부터 담긴 폴더까지. 브레드크럼 하나 때문에 트리 전체를 받지 않으려고 서버가 함께 준다. */
  folderPath: { id: string; name: string }[];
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

/** documents.title 컬럼과 같은 길이(Document.TITLE_MAX_LENGTH). 넘기면 백엔드가 400 을 준다. */
export const DOCUMENT_TITLE_MAX_LENGTH = 300;

export const DOC_ERROR_MESSAGES: Record<string, string> = {
  DOC_001: '문서를 찾을 수 없습니다.',
  DOC_002: '문서 작성자만 수정·삭제할 수 있습니다.',
  DOC_003: '유효하지 않은 문서 카테고리입니다.',
  DOC_004: '프로젝트 멤버가 아닙니다.',
  DOC_005: '회의 참고 문서로 등록되어 있어 삭제할 수 없습니다. 회의에서 먼저 제거해주세요.',
  FOLDER_001: '상위 폴더를 찾을 수 없습니다.',
  FOLDER_002: '프로젝트 멤버가 아닙니다.',
  FOLDER_003: '자기 자신이나 하위 폴더로는 옮길 수 없습니다.',
  COMMON_001: '입력값이 올바르지 않습니다.',
};

/**
 * 폴더 이름 규칙.
 *
 * 허용: 한글(완성형·자모), 영문, 숫자, 공백, 그리고 세 OS 어디서든 파일 이름에 쓸 수 있는
 * `- _ . ( ) [ ]`.
 *
 * `/` 는 여기서 특히 중요하다 — 경로 구분자라 이름에 섞이면 트리 표시와 실제 계층이 어긋난다.
 * 계층은 폴더를 한 단계씩 골라 만드는 것이지 한 줄에 타이핑하는 게 아니다.
 * Windows 가 막는 `\ : * ? " < > |` 도 같은 규칙에 함께 걸린다.
 */
const FOLDER_NAME_ALLOWED_CLASS = '가-힣ㄱ-ㅎㅏ-ㅣa-zA-Z0-9 \\-_.()\\[\\]';
/** 검증용(비전역). 전역 플래그는 lastIndex 가 남아 test() 결과가 호출마다 달라진다. */
const DISALLOWED_CHAR = new RegExp(`[^${FOLDER_NAME_ALLOWED_CLASS}]`);
/** 치환용(전역). */
const DISALLOWED_CHARS = new RegExp(`[^${FOLDER_NAME_ALLOWED_CLASS}]`, 'g');
/** Windows 예약 장치 이름. 확장자를 붙여도 막히므로 뒤를 무시하고 앞부분만 본다. */
const RESERVED_NAME = /^(con|prn|aux|nul|com[1-9]|lpt[1-9])(\..*)?$/i;

/** 백엔드는 255 자까지 받지만(FolderCreateRequest), 한 줄 콤보박스에서 읽히는 길이로 더 좁힌다. */
export const FOLDER_NAME_MAX_LENGTH = 50;

export const FOLDER_NAME_HINT = '한글·영문·숫자와 - _ . ( ) [ ] 만 쓸 수 있습니다.';

/** 입력 단계에서 쓸 수 없는 문자를 걷어낸다. 타이핑뿐 아니라 붙여넣기도 같이 막힌다. */
export function sanitizeFolderName(input: string): string {
  return input.replace(DISALLOWED_CHARS, '').slice(0, FOLDER_NAME_MAX_LENGTH);
}

/** 규칙 위반 사유. 통과하면 null. sanitize 를 통과한 값도 길이·예약어·마침표에서 걸릴 수 있다. */
export function validateFolderName(name: string): string | null {
  const trimmed = name.trim();

  if (!trimmed) return '폴더 이름을 입력해주세요.';
  if (trimmed.length > FOLDER_NAME_MAX_LENGTH) {
    return `폴더 이름은 ${FOLDER_NAME_MAX_LENGTH}자를 넘을 수 없습니다.`;
  }
  if (DISALLOWED_CHAR.test(trimmed)) return FOLDER_NAME_HINT;
  // `.` `..` 는 OS 가 현재·상위 디렉토리로 읽는다. 마침표 규칙보다 먼저 봐야 메시지가 정확하다.
  if (/^\.+$/.test(trimmed)) return '마침표만으로는 폴더 이름을 만들 수 없습니다.';
  // Windows 는 이름 끝의 마침표를 조용히 지운다 — 만든 이름과 실제 이름이 달라진다.
  if (trimmed.endsWith('.')) return '폴더 이름은 마침표로 끝날 수 없습니다.';
  if (RESERVED_NAME.test(trimmed)) return `'${trimmed}' 은(는) 시스템이 예약한 이름입니다.`;

  return null;
}

/**
 * 폴더 이름 입력을 다루는 공통 로직. 쓸 수 없는 문자를 입력 단계에서 걷어내고,
 * 무엇이 걸렸는지·왜 못 만드는지를 한 줄로 알려 준다.
 *
 * 한글 조합 중에는 값을 건드리지 않는다 — 조합 중인 글자를 다시 써 넣으면 IME 가 깨진다.
 */
export function useFolderNameInput(initial = '') {
  const [name, setName] = useState(initial);
  /** 방금 지워낸 문자에 대한 안내. 다음 입력에서 사라진다. */
  const [rejection, setRejection] = useState<string | null>(null);
  const composing = useRef(false);

  const accept = useCallback((raw: string) => {
    const cleaned = sanitizeFolderName(raw);
    if (cleaned === raw) {
      setRejection(null);
    } else if (/[/\\]/.test(raw)) {
      setRejection('경로 구분자(/)는 쓸 수 없습니다. 폴더를 한 단계씩 나눠 만드세요.');
    } else {
      setRejection(FOLDER_NAME_HINT);
    }
    setName(cleaned);
  }, []);

  const trimmed = name.trim();

  return {
    name,
    trimmed,
    rejection,
    /** 규칙 위반 사유. 입력이 비어 있으면 아직 아무 말도 하지 않는다. */
    invalidReason: trimmed.length > 0 ? validateFolderName(trimmed) : null,
    reset: useCallback(() => {
      setName('');
      setRejection(null);
    }, []),
    /** input 에 그대로 펼쳐 붙인다. */
    inputProps: {
      value: name,
      maxLength: FOLDER_NAME_MAX_LENGTH,
      onChange: (e: React.ChangeEvent<HTMLInputElement>) => {
        // 조합 중에는 그대로 둔다. 조합이 끝나는 순간 onCompositionEnd 가 한 번에 거른다.
        if (composing.current) setName(e.target.value);
        else accept(e.target.value);
      },
      onCompositionStart: () => {
        composing.current = true;
      },
      onCompositionEnd: (e: React.CompositionEvent<HTMLInputElement>) => {
        composing.current = false;
        accept(e.currentTarget.value);
      },
    },
  };
}

/** 트리에서 폴더 노드 하나를 찾는다. 없으면 null */
export function findFolder(nodes: TreeNode[], folderId: string): TreeNode | null {
  for (const node of nodes) {
    if (node.type !== 'FOLDER') continue;
    if (node.id === folderId) return node;

    const found = findFolder(node.children, folderId);
    if (found) return found;
  }
  return null;
}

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
export const DOCUMENT_LIST_QUERY_KEY = (projectId: string | number) => [
  'project',
  projectId,
  'documents',
];
export const DOCUMENT_QUERY_KEY = (documentId: string) => ['document', documentId];
/**
 * 모든 문서 상세 캐시의 공통 접두사. 폴더를 옮기거나 이름을 바꾸면 그 아래 모든 문서의
 * folderPath(브레드크럼)가 한꺼번에 낡는데, 어느 문서가 영향받는지 세는 것보다 통째로
 * 무효화하는 편이 싸다.
 */
export const ALL_DOCUMENTS_QUERY_KEY = ['document'];
/** 폴더 검색 캐시의 공통 접두사. 폴더가 바뀌면 이 아래를 통째로 무효화한다. */
export const FOLDER_SEARCH_QUERY_KEY = (projectId: string | number) => [
  'project',
  projectId,
  'folders',
];

/**
 * 문서가 생기거나 바뀌거나 사라지면 **트리와 목록이 함께** 낡는다 — 둘은 같은 문서
 * 집합을 다르게 보여주는 화면이다(탐색기 트리 / 대시보드·회의 패널 목록·차트).
 * 하나만 무효화하면 다른 쪽이 조용히 낡으므로 항상 짝으로 부른다.
 */
export function invalidateDocumentViews(queryClient: QueryClient, projectId: string) {
  queryClient.invalidateQueries({ queryKey: TREE_QUERY_KEY(projectId) });
  queryClient.invalidateQueries({ queryKey: DOCUMENT_LIST_QUERY_KEY(projectId) });
}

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

/** 문서 목록의 한 항목. 트리(TreeNode)와 달리 시각·작성자·카테고리를 갖고 본문은 없다. */
export interface DocumentSummary {
  id: string;
  projectId: number;
  category: DocumentCategory;
  title: string;
  authorId: number;
  folderId: string | null;
  createdAt: string;
  updatedAt: string;
}

/**
 * 프로젝트 문서 목록. 서버는 항상 createdAt 내림차순으로 주고 sort·limit 파라미터가 없다 —
 * "최근 갱신" 같은 다른 정렬은 호출부가 이 한 벌을 받아 정렬해 쓴다(요청을 늘리지 않는다).
 */
export const useProjectDocuments = (projectId: string | undefined) => {
  return useQuery({
    queryKey: DOCUMENT_LIST_QUERY_KEY(projectId ?? ''),
    queryFn: async () => {
      const data = await api.get<DocumentSummary[]>(`/api/projects/${projectId}/documents`);
      return Array.isArray(data) ? data : [];
    },
    enabled: !!projectId,
  });
};

/** 이동 대상을 가리키는 최소 정보. 탐색기 타일·DnD 페이로드가 공유한다. */
export interface MoveNodeInput {
  node: { type: 'FOLDER' | 'DOCUMENT'; id: string; title: string };
  /** 옮겨 넣을 폴더 ID. null 이면 최상위 */
  targetId: string | null;
}

/**
 * 폴더/문서 이동. 이동 다이얼로그와 드래그 앤 드롭이 함께 쓴다.
 * 폴더를 자기 하위로 옮기는 순환은 서버가 409(FOLDER_003)로 거른다 — 클라이언트 검사 없음.
 */
export const useMoveNode = (projectId: string) => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ node, targetId }: MoveNodeInput) =>
      node.type === 'FOLDER'
        ? api.patch(`/api/folders/${node.id}/move`, { parentId: targetId })
        : api.patch(`/api/documents/${node.id}/move`, { folderId: targetId }),
    onSuccess: (_, { node }) => {
      invalidateDocumentViews(queryClient, projectId);
      // 폴더 검색 결과의 path 도 함께 낡는다
      queryClient.invalidateQueries({ queryKey: FOLDER_SEARCH_QUERY_KEY(projectId) });
      if (node.type === 'DOCUMENT') {
        // 문서 상세의 브레드크럼(folderPath)이 낡는다
        queryClient.invalidateQueries({ queryKey: DOCUMENT_QUERY_KEY(node.id) });
      } else {
        // 폴더가 움직이면 하위 모든 문서 상세의 folderPath 가 낡는다
        queryClient.invalidateQueries({ queryKey: ALL_DOCUMENTS_QUERY_KEY });
      }
      toast.success(`'${node.title}' 을(를) 이동했습니다.`);
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(DOC_ERROR_MESSAGES[code] ?? '이동에 실패했습니다.');
    },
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
 *
 * `isSearching` 은 "지금 친 글자에 대한 결과를 아직 모른다"는 뜻이다. 디바운스 대기와 요청 중을
 * 함께 덮는다 — 이걸 구분하지 않으면 keepPreviousData 로 남아 있는 이전 결과를 보고
 * "없는 폴더"라고 단정하게 된다.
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

  const search = useQuery({
    queryKey: [...FOLDER_SEARCH_QUERY_KEY(projectId), parentId ?? 'root', debounced],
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

  return {
    data: search.data,
    isSearching: trimmed.length > 0 && (debounced !== trimmed || search.isFetching),
  };
};
