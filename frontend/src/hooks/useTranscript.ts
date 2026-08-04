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
    // PENDING/PROCESSING 은 배치 STT 가 진행 중 — 5초마다 다시 본다.
    // READY/PARTIAL/FAILED 는 최종 상태라 폴링을 멈춘다 (PARTIAL·FAILED 는 기다려도 안 바뀐다).
    refetchInterval: (query) => {
      const status = query.state.data?.pages.at(-1)?.status;
      return status === 'PENDING' || status === 'PROCESSING' ? 5_000 : false;
    },
  });
