import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';

import { toast } from '@/components/common';
import { TIMELINE_QUERY_KEY } from '@/hooks/useTimeline';
import { api, ApiError } from '@/lib/api';
import {
  GENERATION_COPY,
  isRegenerationRunning,
  regenerateButtonState,
  type RegenerateButtonState,
  type TimelineGenerationMode,
} from '@/lib/timelineRegeneration';

export type TimelineRegenerationStatus = 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED';

/**
 * 재생성 잡의 진행 상태. **결과물(연혁 항목)은 여기 없다** — `COMPLETED` 를 보면
 * 연혁을 다시 받아야 새 요약이 보인다.
 */
export interface TimelineRegenerationJob {
  jobId: number;
  /** 그 주 월요일 `YYYY-MM-DD` */
  periodStart: string;
  status: TimelineRegenerationStatus;
  failureReason: string | null;
  updatedAt: string;
}

const REGENERATION_ERROR_MESSAGES: Record<string, string> = {
  TIMELINE_001: '이 프로젝트의 멤버만 이용할 수 있습니다.',
  TIMELINE_004: '구간의 시작일이 월요일이어야 합니다.',
  TIMELINE_006: '재생성 작업을 찾을 수 없습니다.',
};

export function regenerationErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.code && REGENERATION_ERROR_MESSAGES[error.code]) {
    return REGENERATION_ERROR_MESSAGES[error.code];
  }
  return '타임라인 생성을 요청하지 못했습니다. 잠시 후 다시 시도해 주세요.';
}

/** 연혁 목록(`TIMELINE_QUERY_KEY`)의 prefix 무효화가 이 잡까지 다시 받게 하지 않도록 뿌리를 나눈다 */
export const TIMELINE_REGENERATION_QUERY_KEY = (projectId: string, week: string) => [
  'timelineRegeneration',
  String(projectId),
  week,
];

/** 실측 70초짜리 작업이다 — 더 촘촘히 물어도 얻는 건 없고 요청 수만 는다 */
const POLL_MS = 4_000;

export interface TimelineRegeneration {
  regenerate: () => void;
  button: RegenerateButtonState;
}

/**
 * 한 구간(주)의 요약 생성 — 요청(202)과 잡 상태 폴링을 한 훅으로 묶는다.
 *
 * 부르는 자리가 둘이다: 항목이 없는 **빈 화면**(`create`)과 **이번 주 상세**(`recreate`).
 * 서버 쪽은 한 API 이고 기존 항목이 없으면 새로 만들어 주므로 훅도 하나다 — 갈리는 것은
 * 사용자에게 보이는 문구뿐이라 `mode` 로 받는다.
 *
 * `COMPLETED` 를 보면 연혁 목록을 무효화한다. 잡 응답에는 결과물이 없어서(계약)
 * 목록을 다시 받지 않으면 화면은 이전 상태로 남는다.
 *
 * 진행 중인 잡을 **쿼리 캐시**에 두는 이유: jobId 를 컴포넌트 state 로 들면 다른 구간을
 * 골라 패널이 다시 마운트될 때 70초짜리 작업의 끝을 놓친다. 캐시에 있으면 돌아왔을 때
 * 폴링이 그대로 이어진다.
 */
export const useTimelineRegeneration = (
  projectId: string,
  /** 그 주 월요일 `YYYY-MM-DD` — 서버가 준 `periodStart` 를 그대로 넘긴다 */
  week: string,
  mode: TimelineGenerationMode,
): TimelineRegeneration => {
  const queryClient = useQueryClient();
  const queryKey = TIMELINE_REGENERATION_QUERY_KEY(projectId, week);

  const { data: job } = useQuery({
    queryKey,
    queryFn: ({ queryKey: key }) => {
      // 캐시에 잡이 있을 때만 enabled 가 열리므로 여기서 jobId 가 비는 경우는 없다
      const jobId = queryClient.getQueryData<TimelineRegenerationJob>(key)?.jobId;
      return api.get<TimelineRegenerationJob>(
        `/api/projects/${projectId}/timeline/regenerations/${jobId}`,
      );
    },
    // 요청 전에는 물어볼 잡 자체가 없다. 뮤테이션이 첫 값을 심으면 그때부터 폴링이 돈다.
    enabled: (query) => query.state.data !== undefined,
    refetchInterval: (query) => (isRegenerationRunning(query.state.data?.status) ? POLL_MS : false),
    staleTime: 0,
  });

  const mutation = useMutation({
    mutationFn: () =>
      api.post<{ jobId: number }>(`/api/projects/${projectId}/timeline/${week}/regenerate`),
    onSuccess: ({ jobId }) => {
      // 폴링이 읽을 첫 값 — 방금 만들어진 잡이라 PENDING 이다. 이 값이 들어와야 위 쿼리가 열린다.
      queryClient.setQueryData<TimelineRegenerationJob>(queryKey, {
        jobId,
        periodStart: week,
        status: 'PENDING',
        failureReason: null,
        updatedAt: new Date().toISOString(),
      });
    },
    onError: (error) => toast.error(regenerationErrorMessage(error)),
  });

  const status = job?.status;
  useEffect(() => {
    if (status !== 'COMPLETED') return;
    void queryClient.invalidateQueries({ queryKey: TIMELINE_QUERY_KEY(projectId) });
    // 같은 구간을 몇 번 만들어도 토스트는 한 장이다(id 가 같으면 교체된다)
    toast.success(GENERATION_COPY[mode].done, { id: `timeline-regeneration-${week}` });
    // 끝난 잡은 지운다 — 남겨 두면 다음에 이 구간을 열 때 지난 라운드의 상태가 그대로 보인다
    queryClient.removeQueries({ queryKey: TIMELINE_REGENERATION_QUERY_KEY(projectId, week) });
  }, [status, projectId, week, mode, queryClient]);

  return {
    regenerate: () => mutation.mutate(),
    button: regenerateButtonState({
      mode,
      requesting: mutation.isPending,
      status,
      failureReason: job?.failureReason,
    }),
  };
};
