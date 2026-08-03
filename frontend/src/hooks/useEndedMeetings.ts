import { useQuery } from '@tanstack/react-query';

import type { Meeting } from '@/hooks/useMeetings';
import { api } from '@/lib/api';

/** 종료된 회의. 목록 응답과 같은 형태에 종료 시각이 붙는다. */
export interface EndedMeeting extends Meeting {
  endedAt: string;
}

export const ENDED_MEETINGS_QUERY_KEY = (projectId: string | number) => [
  'meetings',
  String(projectId),
  'ended',
];

/** 회의록 아카이브용 — 일반 목록(useMeetings)은 종료 회의를 걸러내므로 별도 엔드포인트를 쓴다. */
export const useEndedMeetings = (projectId: string | undefined) =>
  useQuery({
    queryKey: ENDED_MEETINGS_QUERY_KEY(projectId ?? ''),
    queryFn: () => api.get<EndedMeeting[]>(`/api/projects/${projectId}/meetings/ended`),
    enabled: !!projectId,
  });
