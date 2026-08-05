import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { toast } from '@/components/common';
import { MEETINGS_QUERY_KEY, MEETING_DETAIL_QUERY_KEY } from '@/hooks/useMeetings';
import { SESSION_PROGRESS_QUERY_KEY } from '@/hooks/useSessionProgress';
import { ApiError, api } from '@/lib/api';

// 백엔드 meeting/domain/SessionStatus.java 와 1:1 대응
export type SessionStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'ENDED';

export interface Session {
  id: number;
  topic: string;
  durationMinutes: number;
  goals: string[];
  status: SessionStatus;
  startedAt: string | null;
  endedAt: string | null;
}

export interface SessionsResponse {
  startAt: string;
  endAt: string;
  sessions: Session[];
}

export interface SetSessionsRequest {
  sessions: {
    topic: string;
    durationMinutes: number;
    goals: string[];
  }[];
}

export const SESSIONS_QUERY_KEY = (meetingId: string | number) => ['sessions', String(meetingId)];

export const useMeetingSessions = (
  meetingId: string | undefined,
  /** 세션 시간이 바뀌면 회의 목록의 총 소요시간도 낡는다 — 무효화에 쓴다 */
  projectId?: string,
) => {
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: SESSIONS_QUERY_KEY(meetingId ?? ''),
    queryFn: () => api.get<SessionsResponse>(`/api/meetings/${meetingId}/sessions`),
    enabled: !!meetingId,
  });

  const mutation = useMutation({
    mutationFn: (data: SetSessionsRequest) =>
      api.put<SessionsResponse>(`/api/meetings/${meetingId}/sessions`, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: SESSIONS_QUERY_KEY(meetingId ?? '') });
      // 세션을 다시 저장하면 서버가 세션을 전부 재생성한다 — 진행 상태(총 개수·현재/다음)도
      // 초기화된다. 다른 루트라 접두사로 덮이지 않아 따로 무효화해야 한다.
      queryClient.invalidateQueries({ queryKey: SESSION_PROGRESS_QUERY_KEY(meetingId ?? '') });
      // 종료 예정 시각(startAt + 소요시간 합)이 바뀐다
      queryClient.invalidateQueries({ queryKey: MEETING_DETAIL_QUERY_KEY(meetingId ?? '') });
      if (projectId) {
        queryClient.invalidateQueries({ queryKey: MEETINGS_QUERY_KEY(projectId) });
      }
    },
    onError: (error) => {
      // 호출부가 자기 문구로 알리고 싶으면 mutate 의 onError 로 덮어쓸 수 있다
      if (error instanceof ApiError && error.status === 403) {
        toast.error('호스트만 세션을 수정할 수 있습니다.');
        return;
      }
      toast.error('세션 저장에 실패했습니다.');
    },
  });

  return { ...query, saveSessions: mutation.mutate, isSaving: mutation.isPending };
};
