import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

// 백엔드 meeting/domain/ParticipantRole.java 와 1:1 대응
export type MeetingRole = 'HOST' | 'PARTICIPANT';

export interface Meeting {
  id: number;
  title: string;
  startAt: string;
  totalDurationMinutes: number;
  hostName: string;
  participantCount: number;
  topics: string[];
}

export const MEETINGS_QUERY_KEY = (projectId: string | number) => ['meetings', String(projectId)];

export const useMeetings = (projectId: string | undefined) => {
  return useQuery({
    queryKey: MEETINGS_QUERY_KEY(projectId ?? ''),
    queryFn: () => api.get<Meeting[]>(`/api/projects/${projectId}/meetings`),
    enabled: !!projectId,
  });
};
