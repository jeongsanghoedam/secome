import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

export type TranscriptStatus = 'PENDING' | 'PROCESSING' | 'READY' | 'PARTIAL' | 'FAILED';

export interface Utterance {
  utteranceId: number;
  agendaItemId: number;
  text: string;
  startedAt: string;
  endedAt: string;
}

interface TranscriptPage {
  status: TranscriptStatus;
  utterances: Utterance[];
  nextCursor: number | null;
  hasNext: boolean;
}

export interface Transcript {
  status: TranscriptStatus;
  utterances: Utterance[];
}

const PAGE_SIZE = 500;

export const TRANSCRIPT_QUERY_KEY = (meetingId: string | number) => [
  'transcript',
  String(meetingId),
];

/**
 * 회의 대화 로그 전량. 커서로 끝까지 당겨 한 덩어리로 준다 —
 * 읽는 화면이 전체 로그라서 페이지 UI 가 필요 없고, 회의 하나 분량이 상한이다.
 * ponytail: 수 시간짜리 회의에서 무거워지면 그때 무한 스크롤로 바꾼다.
 */
export const useTranscript = (meetingId: string | undefined) =>
  useQuery({
    queryKey: TRANSCRIPT_QUERY_KEY(meetingId ?? ''),
    queryFn: async (): Promise<Transcript> => {
      const utterances: Utterance[] = [];
      let cursor: number | null = null;
      let status: TranscriptStatus = 'PENDING';
      for (;;) {
        const query = cursor === null ? `size=${PAGE_SIZE}` : `cursor=${cursor}&size=${PAGE_SIZE}`;
        const page: TranscriptPage = await api.get<TranscriptPage>(
          `/api/meetings/${meetingId}/transcript?${query}`,
        );
        status = page.status;
        utterances.push(...page.utterances);
        if (!page.hasNext || page.nextCursor === null) break;
        cursor = page.nextCursor;
      }
      return { status, utterances };
    },
    enabled: !!meetingId,
    // PENDING/PROCESSING 은 배치 STT 가 진행 중 — 5초마다 다시 본다.
    // READY/PARTIAL/FAILED 는 최종 상태라 폴링을 멈춘다 (PARTIAL·FAILED 는 기다려도 안 바뀐다).
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === 'PENDING' || status === 'PROCESSING' ? 5_000 : false;
    },
  });
