import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { api } from '@/lib/api';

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

export const useMeetingSessions = (meetingId: string | undefined) => {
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
    },
  });

  return { ...query, saveSessions: mutation.mutate, isSaving: mutation.isPending };
};
