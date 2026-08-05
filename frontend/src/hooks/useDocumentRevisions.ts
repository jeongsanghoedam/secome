import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { toast } from '@/components/common';
import {
  DOCUMENT_QUERY_KEY,
  DocumentCategory,
  invalidateDocumentViews,
} from '@/hooks/useDocuments';
import { api, ApiError } from '@/lib/api';

/** 갱신을 추천받은 문서. MEETING_NOTE 는 서버가 제외하고 준다. */
export interface RevisionRecommendation {
  documentId: string;
  title: string;
  category: DocumentCategory;
}

export type RevisionStatus =
  | 'PENDING'
  | 'PROCESSING'
  | 'COMPLETED'
  | 'FAILED'
  | 'APPLIED'
  | 'REJECTED';

export interface RevisionSuggestion {
  suggestionId: number;
  documentId: string;
  documentTitle: string;
  status: RevisionStatus;
  /** 요청 시점 원문 스냅샷 (diff 기준). PENDING/PROCESSING 이면 null */
  originalContent: string | null;
  /** AI 가 고친 전문. COMPLETED 일 때만 채워진다 */
  suggestedContent: string | null;
  failureReason: string | null;
  createdAt: string;
}

const REVISION_ERROR_MESSAGES: Record<string, string> = {
  DOC_004: '이 프로젝트의 멤버만 이용할 수 있습니다.',
  DOC_001: '문서를 찾을 수 없거나 갱신 대상이 아닙니다.',
  MINUTES_001: '회의록을 먼저 생성해 주세요.',
  REVISION_001: '이미 진행 중인 갱신 작업이 있습니다. 완료된 뒤 다시 시도해 주세요.',
  REVISION_002: '이미 처리됐거나 아직 완료되지 않은 제안입니다.',
  REVISION_003: '검토하는 사이 문서가 수정됐어요. 갱신을 다시 요청해 주세요.',
  REVISION_004: '제안을 찾을 수 없습니다.',
};

export function revisionErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.code && REVISION_ERROR_MESSAGES[error.code]) {
    return REVISION_ERROR_MESSAGES[error.code];
  }
  return 'AI 서버 호출에 실패했습니다. 잠시 후 다시 시도해 주세요.';
}

export const REVISION_SUGGESTIONS_QUERY_KEY = (meetingId: string | number) => [
  'documentRevisions',
  String(meetingId),
];

/**
 * 갱신 잡 상태 폴링 — 이 회의의 최신 잡 기준 제안 목록. 잡이 없으면 빈 배열.
 * 진행 중(PENDING/PROCESSING)인 제안이 남아 있는 동안만 4초 간격으로 다시 본다.
 */
export const useRevisionSuggestions = (
  projectId: string | undefined,
  meetingId: string | undefined,
) =>
  useQuery({
    // 팩토리 키를 prefix 로 두고 projectId 를 뒤에 붙인다 — 뮤테이션의 prefix 무효화가 그대로 맞는다
    queryKey: [...REVISION_SUGGESTIONS_QUERY_KEY(meetingId ?? ''), projectId],
    queryFn: async () => {
      const data = await api.get<{ suggestions: RevisionSuggestion[] }>(
        `/api/projects/${projectId}/meetings/${meetingId}/document-revisions`,
      );
      return data.suggestions;
    },
    enabled: !!projectId && !!meetingId,
    refetchInterval: (query) => {
      const suggestions = query.state.data;
      const inProgress = suggestions?.some(
        (s) => s.status === 'PENDING' || s.status === 'PROCESSING',
      );
      return inProgress ? 4_000 : false;
    },
    // 탭이 숨겨져 있어도 위 폴링을 이어간다 — 다른 앱으로 넘어간 사용자에게 OS 알림을 띄우려면
    // 숨은 동안에도 완료를 알아채야 한다(JobWatcher). 진행 중인 제안이 없어지면 스스로 멈춘다.
    refetchIntervalInBackground: true,
  });

// 제안 키(documentRevisions prefix) 밖에 둔다 — 잡 생성·적용·거절의 prefix 무효화가
// 추천을 다시 POST 하게 만들면 안 된다
export const REVISION_RECOMMENDATIONS_QUERY_KEY = (
  meetingId: string | number,
  projectId: string,
) => ['documentRevisionRecommendations', String(meetingId), projectId];

/**
 * 갱신 대상 추천. POST 지만 상태를 만들지 않는 동기 조회(nano, 1~5초)라 useQuery 로 다룬다.
 * 한 번 받은 추천은 캐시에 살아 있어 페이지를 나갔다 와도 고르던 자리로 돌아온다 —
 * 라운드가 끝나는 지점(갱신 요청·취소)에서 명시적으로 지운다.
 */
export const useRevisionRecommendations = (projectId: string, meetingId: string) =>
  useQuery({
    queryKey: REVISION_RECOMMENDATIONS_QUERY_KEY(meetingId, projectId),
    queryFn: async () => {
      const data = await api.post<{ recommendations: RevisionRecommendation[] }>(
        `/api/projects/${projectId}/meetings/${meetingId}/document-revisions/recommendations`,
      );
      return data.recommendations;
    },
    staleTime: Infinity,
    // ponytail: 30분 지나면 gc — 그 뒤 돌아오면 추천을 새로 받는다 (회의록이 바뀌었을 수 있다)
    gcTime: 30 * 60_000,
  });

/** 갱신 잡 생성(202). 결과는 폴링으로 확인한다. */
export const useCreateRevisionJob = (projectId: string, meetingId: string) => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (documentIds: string[]) =>
      api.post<{ suggestionIds: number[] }>(
        `/api/projects/${projectId}/meetings/${meetingId}/document-revisions`,
        { documentIds },
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({
        queryKey: REVISION_SUGGESTIONS_QUERY_KEY(meetingId),
      });
    },
    onError: (error) => toast.error(revisionErrorMessage(error)),
  });
};

/** 제안 적용 — 문서 본문에 반영된다. 멤버면 작성자가 아니어도 가능(회의 결과 반영 결정). */
export const useApplySuggestion = (projectId: string, meetingId: string) => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (suggestion: RevisionSuggestion) =>
      api.post<void>(
        `/api/projects/${projectId}/document-revisions/${suggestion.suggestionId}/apply`,
      ),
    onSuccess: (_, suggestion) => {
      toast.success(`"${suggestion.documentTitle}" 문서에 반영했습니다.`, {
        href: `/projects/${projectId}/documents/${suggestion.documentId}`,
      });
      // 문서 본문이 바뀌었다 — 상세 캐시와 목록(updatedAt 정렬)을 함께 갱신한다
      void queryClient.invalidateQueries({ queryKey: DOCUMENT_QUERY_KEY(suggestion.documentId) });
      invalidateDocumentViews(queryClient, projectId);
      void queryClient.invalidateQueries({ queryKey: REVISION_SUGGESTIONS_QUERY_KEY(meetingId) });
    },
    onError: (error) => {
      toast.error(revisionErrorMessage(error));
      // 충돌(409)이면 화면의 제안 상태가 낡았다 — 다시 받아 현재 상태를 보여준다
      void queryClient.invalidateQueries({ queryKey: REVISION_SUGGESTIONS_QUERY_KEY(meetingId) });
    },
  });
};

/** 제안 거절 — 문서는 손대지 않는다. */
export const useRejectSuggestion = (projectId: string, meetingId: string) => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (suggestion: RevisionSuggestion) =>
      api.post<void>(
        `/api/projects/${projectId}/document-revisions/${suggestion.suggestionId}/reject`,
      ),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: REVISION_SUGGESTIONS_QUERY_KEY(meetingId) });
    },
    onError: (error) => {
      toast.error(revisionErrorMessage(error));
      void queryClient.invalidateQueries({ queryKey: REVISION_SUGGESTIONS_QUERY_KEY(meetingId) });
    },
  });
};
