import { useInfiniteQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

export type TranscriptStatus = 'PENDING' | 'PROCESSING' | 'READY' | 'PARTIAL' | 'FAILED';

export interface Utterance {
  utteranceId: number;
  agendaItemId: number;
  text: string;
  startedAt: string;
  endedAt: string;
}

export interface TranscriptPage {
  status: TranscriptStatus;
  utterances: Utterance[];
  nextCursor: number | null;
  hasNext: boolean;
}

const PAGE_SIZE = 200;

/** 더 기다려도 바뀌지 않는 상태 (PARTIAL·FAILED 도 최종이다) */
export const isTranscriptSettled = (status: TranscriptStatus | undefined) =>
  status === 'READY' || status === 'PARTIAL' || status === 'FAILED';

export const TRANSCRIPT_QUERY_KEY = (meetingId: string | number) => [
  'transcript',
  String(meetingId),
];

/**
 * 회의 대화 로그 — 커서 기반 무한 스크롤. 화면이 바닥 근처에 닿을 때마다
 * 다음 페이지를 당긴다. 전량 선로딩은 긴 회의에서 초기 진입을 무겁게 해 걷어냈다.
 */
export const useTranscript = (meetingId: string | undefined) =>
  useInfiniteQuery({
    queryKey: TRANSCRIPT_QUERY_KEY(meetingId ?? ''),
    initialPageParam: null as number | null,
    queryFn: async ({ pageParam }): Promise<TranscriptPage> => {
      const query =
        pageParam === null ? `size=${PAGE_SIZE}` : `cursor=${pageParam}&size=${PAGE_SIZE}`;
      return api.get<TranscriptPage>(`/api/meetings/${meetingId}/transcript?${query}`);
    },
    getNextPageParam: (last) => (last.hasNext ? last.nextCursor : null),
    enabled: !!meetingId,
    /**
     * 완성된 로그는 불변이다 — 그런데 무한 쿼리의 재요청은 **로드된 모든 페이지**를 다시
     * 받는다. 전역 포커스 갱신까지 켜진 지금, 긴 회의(수천 행)를 끝까지 내려본 뒤 탭에
     * 돌아올 때마다 전량 재다운로드가 된다. 최종 상태면 낡지 않게 두고, 진행 중일 때만
     * 열어 둔다(그때는 돌아온 즉시 최신 진행분을 보는 게 맞다).
     * 종료 시 invalidate 는 staleTime 과 무관하게 여전히 다시 받아온다.
     */
    staleTime: (query) =>
      isTranscriptSettled(query.state.data?.pages.at(-1)?.status) ? Infinity : 0,
    // PENDING/PROCESSING 은 배치 STT 가 진행 중 — 그동안만 다시 본다.
    // 위와 같은 이유로 촘촘하게 물지 않는다. 완료 자체는 전역 워처(JobWatcher)가 알려준다.
    refetchInterval: (query) => {
      const status = query.state.data?.pages.at(-1)?.status;
      return status === 'PENDING' || status === 'PROCESSING' ? 10_000 : false;
    },
    // 탭이 숨겨져 있어도 위 폴링을 이어간다 — 회의를 끝내고 다른 앱으로 넘어간 사용자에게
    // OS 알림을 띄우려면 숨은 동안에도 완료를 알아채야 한다. 최종 상태에서 스스로 멈춘다.
    refetchIntervalInBackground: true,
  });
