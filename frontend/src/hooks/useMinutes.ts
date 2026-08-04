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
 * 회의록 조회. 404(아직 안 만듦)만 null 로 돌려주고 — 화면은 이때 생성 버튼을 보여준다 —
 * 그 밖의 실패(403·500·네트워크)는 에러로 던진다. 전부 null 로 삼키면 이미 있는
 * 회의록 위에 "없음 + 생성 버튼"이 떠서 잘못된 상태를 보여주게 된다.
 */
export const useMinutes = (meetingId: string | undefined) =>
  useQuery({
    queryKey: MINUTES_QUERY_KEY(meetingId ?? ''),
    queryFn: async (): Promise<Minutes | null> => {
      try {
        return await api.get<Minutes>(`/api/meetings/${meetingId}/minutes`);
      } catch (error) {
        if (error instanceof ApiError && error.status === 404) return null;
        throw error;
      }
    },
    enabled: !!meetingId,
  });

/**
 * 회의록 수정. 프로젝트 멤버 누구나 제목·본문을 고칠 수 있다.
 * 409(MINUTES_002)는 낙관적 락 충돌 — 다른 사람이 먼저 고친 것이므로 최신본을 다시 받아온다.
 */
export const useUpdateMinutes = (meetingId: string | undefined) => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (body: { title: string; content: string }) =>
      api.patch<Minutes>(`/api/meetings/${meetingId}/minutes`, body),
    onSuccess: (minutes) => {
      queryClient.setQueryData(MINUTES_QUERY_KEY(meetingId ?? ''), minutes);
      toast.success('회의록을 수정했습니다.');
    },
    onError: (error) => {
      const code = error instanceof ApiError ? error.code : undefined;
      if (code === 'MINUTES_002') {
        toast.error('다른 사용자가 먼저 수정했습니다. 최신 내용을 확인한 뒤 다시 시도해 주세요.');
        void queryClient.invalidateQueries({ queryKey: MINUTES_QUERY_KEY(meetingId ?? '') });
        return;
      }
      if (code === 'MEETING_004') {
        toast.error('프로젝트 멤버만 회의록을 수정할 수 있습니다.');
        return;
      }
      toast.error('회의록 수정에 실패했습니다. 잠시 후 다시 시도해 주세요.');
    },
  });
};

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
