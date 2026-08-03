import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { toast } from '@/components/common';
import { api, ApiError } from '@/lib/api';

export interface Minutes {
  minutesId: number;
  meetingId: number;
  title: string;
  /** AI 가 요약한 마크다운 본문 */
  content: string;
  authorId: number;
  updatedAt: string;
}

export const MINUTES_QUERY_KEY = (meetingId: string | number) => ['minutes', String(meetingId)];

/**
 * 회의록 조회. 불러오기에 실패하면(404 MINUTES_001 포함) 회의록이 없는 것으로 간주하고
 * null 을 돌려준다 — 화면은 이때 생성 버튼을 보여준다. 에러로 던지지 않는다.
 */
export const useMinutes = (meetingId: string | undefined) =>
  useQuery({
    queryKey: MINUTES_QUERY_KEY(meetingId ?? ''),
    queryFn: async (): Promise<Minutes | null> => {
      try {
        return await api.get<Minutes>(`/api/meetings/${meetingId}/minutes`);
      } catch {
        return null;
      }
    },
    enabled: !!meetingId,
  });

/**
 * AI 회의록 생성. 서버가 저장된 대화 로그를 모아 AI 를 부른다 — 최대 3분 걸리는 느린 뮤테이션이라
 * 호출부는 isPending 동안 진행 안내를 보여줘야 한다.
 */
export const useGenerateMinutes = (meetingId: string | undefined) => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: () => api.post<Minutes>(`/api/meetings/${meetingId}/minutes`),
    onSuccess: (minutes) => {
      queryClient.setQueryData(MINUTES_QUERY_KEY(meetingId ?? ''), minutes);
    },
    onError: (error) => {
      if (error instanceof ApiError && error.code === 'MINUTES_003') {
        // 이미 누가 먼저 만들었다 — 실패가 아니라 "가서 보면 된다".
        void queryClient.invalidateQueries({ queryKey: MINUTES_QUERY_KEY(meetingId ?? '') });
        return;
      }
      if (error instanceof ApiError && error.code === 'MINUTES_004') {
        toast.error('대화 기록이 없어 아직 회의록을 생성할 수 없습니다.');
        return;
      }
      toast.error('회의록 생성에 실패했습니다. 잠시 후 다시 시도해 주세요.');
    },
  });
};
