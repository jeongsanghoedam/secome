import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

/**
 * 구간의 성격.
 * - `ACTUAL`   지났거나 진행 중인 주의 요약
 * - `FORECAST` 아직 오지 않은 주의 제안. `body` 에 `forecasts` 만 있고 숫자는 전부 0 이다 — 정상이다
 */
export type TimelineKind = 'ACTUAL' | 'FORECAST';

export type ForecastConfidence = 'HIGH' | 'LOW';

/**
 * 지난 제안의 채점.
 * `NOT_MENTIONED` 는 "안 했다"가 아니라 **회의록에 언급이 없어 판정할 수 없다**는 뜻이라,
 * 화면에서 `NOT_DONE`(실패)과 반드시 다르게 보여야 한다.
 */
export type ForecastVerdict = 'DONE' | 'NOT_DONE' | 'NOT_MENTIONED';

export interface TimelineDecision {
  statement: string;
  rationale: string;
}

export interface TimelineChangedDoc {
  title: string;
  summary: string;
}

export interface TimelineOpenIssue {
  statement: string;
  reason: string;
}

export interface TimelineResolvedItem {
  statement: string;
  evidence: string;
}

export interface TimelineForecast {
  /** 지금은 'NEXT' 만 관측된다. 구간 자체가 어느 주인지 말해 주므로 화면은 분기하지 않는다. */
  horizon: string;
  statement: string;
  reason: string;
  confidence: ForecastConfidence;
}

export interface TimelineForecastReview {
  statement: string;
  verdict: ForecastVerdict;
  evidence: string;
}

/**
 * 구간 상세. 종류에 따라 없는 갈래가 있다(FORECAST 는 `forecasts` 뿐) —
 * 배열은 모두 선택이고, 읽는 쪽에서 `?? []` 로 받는다.
 */
export interface TimelineBody {
  headline?: string;
  decisions?: TimelineDecision[];
  changedDocs?: TimelineChangedDoc[];
  openIssues?: TimelineOpenIssue[];
  resolved?: TimelineResolvedItem[];
  forecasts?: TimelineForecast[];
  forecastReview?: TimelineForecastReview[];
}

export interface TimelineEntry {
  /** 그 주 월요일(한국 시각) `YYYY-MM-DD` */
  periodStart: string;
  kind: TimelineKind;
  headline: string;
  meetingCount: number;
  decisionCount: number;
  appliedRevisionCount: number;
  openIssueCount: number;
  resolvedCount: number;
  generatedAt: string;
  body: TimelineBody;
}

interface TimelineResponse {
  entries: TimelineEntry[];
}

/**
 * 같은 `periodStart` 에 ACTUAL 과 FORECAST 가 함께 올 수 있다 — 지난주에 예측했던 주가
 * 지나간 경우다. 그때는 실제로 일어난 일(ACTUAL)이 이긴다.
 * 서버가 맞춰 준 `periodStart` 내림차순은 건드리지 않는다.
 */
export function preferActual(entries: TimelineEntry[]): TimelineEntry[] {
  const settled = new Set(
    entries.filter((entry) => entry.kind === 'ACTUAL').map((entry) => entry.periodStart),
  );
  return entries.filter((entry) => entry.kind === 'ACTUAL' || !settled.has(entry.periodStart));
}

export const TIMELINE_QUERY_KEY = (projectId: string | number) => [
  'project',
  String(projectId),
  'timeline',
];

/**
 * 프로젝트 연혁 — 주 단위 요약과 다음 주 제안. 최신 주가 앞에 온다.
 *
 * 배치로 만들어지는 요약이라 몇 초 단위로 바뀌지 않는다 — 대시보드 위젯과 연혁 페이지가
 * 같은 캐시를 나눠 쓰도록 staleTime 을 넉넉히 둔다.
 */
export const useTimeline = (projectId: string | undefined) => {
  return useQuery({
    queryKey: TIMELINE_QUERY_KEY(projectId ?? ''),
    queryFn: async () => {
      const { entries } = await api.get<TimelineResponse>(`/api/projects/${projectId}/timeline`);
      return preferActual(entries ?? []);
    },
    enabled: !!projectId,
    staleTime: 5 * 60_000,
  });
};
