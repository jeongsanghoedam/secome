import { useQueries } from '@tanstack/react-query';

import { useEndedMeetings, type EndedMeeting } from '@/hooks/useEndedMeetings';
import { MINUTES_QUERY_KEY, type Minutes } from '@/hooks/useMinutes';
import { ApiError, api } from '@/lib/api';

/**
 * 회의록을 찾아볼 종료 회의 수.
 *
 * 프로젝트 단위 회의록 목록 API 가 없어서(회의별 조회만 있다) 최근 종료 회의를 하나씩
 * 두드려 보는 수밖에 없다 — 요청 수를 이만큼으로 묶는다. 최근 3번의 회의가 모두 회의록
 * 없이 끝났다면 대시보드에는 안 띄우고, 그런 과거 회의록은 회의록 페이지에서 찾는다.
 */
const PROBE_LIMIT = 3;

export interface LatestMinutes {
  minutes: Minutes;
  meeting: EndedMeeting;
}

/**
 * 가장 최근에 작성된 회의록 1건. 종료 회의 목록(endedAt 내림차순)의 앞 몇 건을 병렬로
 * 조회해 처음 발견된 것을 준다. 회의록 페이지와 같은 쿼리 키를 써서 캐시를 공유한다.
 */
export const useLatestMinutes = (projectId: string | undefined) => {
  const { data: endedMeetings = [], isLoading: meetingsLoading } = useEndedMeetings(projectId);
  const candidates = endedMeetings.slice(0, PROBE_LIMIT);

  const probes = useQueries({
    queries: candidates.map((meeting) => ({
      queryKey: MINUTES_QUERY_KEY(meeting.id),
      queryFn: async (): Promise<Minutes | null> => {
        try {
          return await api.get<Minutes>(`/api/meetings/${meeting.id}/minutes`);
        } catch (error) {
          // 아직 생성되지 않은 회의록은 404 — 없는 것으로 본다(useMinutes 와 같은 규약)
          if (error instanceof ApiError && error.status === 404) return null;
          throw error;
        }
      },
    })),
  });

  const found = probes.findIndex((probe) => probe.data);
  const minutes = found >= 0 ? probes[found].data : null;

  return {
    data: minutes ? ({ minutes, meeting: candidates[found] } as LatestMinutes) : null,
    isLoading: meetingsLoading || probes.some((probe) => probe.isLoading),
  };
};
